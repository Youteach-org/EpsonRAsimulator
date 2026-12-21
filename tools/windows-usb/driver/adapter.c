/* Development UDE adapter. No default USB identity and no automatic plug-in.
 * The admin broker supplies a validated descriptor profile after connecting its
 * backend. Vendor control requests fail explicitly until characterized.
 * Not deployment-qualified: see README and kernel validation gates. */
#include <ntddk.h>
#pragma warning(push)
#pragma warning(disable:4324) /* WDK's explicitly aligned request structures. */
#include <wdf.h>
#pragma warning(pop)
#include <usb.h>
#include <usbdlib.h>
#include <wdfusb.h>
#include <initguid.h>
#include <usbioctl.h>
#include <usbiodef.h>
#include <udecx.h>
#include "../shared/bridge_core.h"

#define RA_IOCTL(n) CTL_CODE(FILE_DEVICE_UNKNOWN, 0x800+(n), METHOD_BUFFERED, FILE_READ_DATA|FILE_WRITE_DATA)
#define RA_ATTACH RA_IOCTL(0)
#define RA_READ RA_IOCTL(1)
#define RA_WRITE RA_IOCTL(2)
#define RA_MAX_PENDING 32
typedef struct {
    WDFSPINLOCK Lock;
    WDFQUEUE Pending;
    UDECXUSBDEVICE Usb;
    WDFFILEOBJECT Owner;
    RA_RING In, Out;
    BOOLEAN Online;
    ULONG CompletingReads;
    KEVENT ReadsCompleted;
    ULONGLONG LastPollMs;
} ADAPTER;
WDF_DECLARE_CONTEXT_TYPE_WITH_NAME(ADAPTER, GetAdapter)
typedef struct { UCHAR Address; } PIPE;
WDF_DECLARE_CONTEXT_TYPE_WITH_NAME(PIPE, GetPipe)
typedef struct { WDFDEVICE Device; WDFQUEUE Queue; WDFWORKITEM FinishPurge; UCHAR Address; } ENDPOINT;
WDF_DECLARE_CONTEXT_TYPE_WITH_NAME(ENDPOINT, GetEndpoint)
typedef struct { UDECXUSBENDPOINT Endpoint; } PURGE_WORK;
WDF_DECLARE_CONTEXT_TYPE_WITH_NAME(PURGE_WORK, GetPurgeWork)

DRIVER_INITIALIZE DriverEntry;
EVT_WDF_DRIVER_DEVICE_ADD AddDevice;
EVT_WDF_IO_QUEUE_IO_DEVICE_CONTROL BrokerIo;
EVT_WDF_IO_QUEUE_IO_INTERNAL_DEVICE_CONTROL UsbIo;
EVT_WDF_FILE_CLEANUP BrokerCleanup;
EVT_WDF_IO_QUEUE_IO_CANCELED_ON_QUEUE CancelRead;
EVT_UDECX_WDF_DEVICE_QUERY_USB_CAPABILITY Capability;
EVT_UDECX_USB_ENDPOINT_RESET ResetEndpoint;
EVT_UDECX_USB_ENDPOINT_START StartEndpoint;
EVT_UDECX_USB_ENDPOINT_PURGE PurgeEndpoint;
EVT_WDF_IO_QUEUE_STATE EndpointPurged;
EVT_WDF_IO_QUEUE_STATE PendingPurged;
EVT_WDF_WORKITEM FinishPurge;
EVT_WDF_TIMER Watchdog;

static void CompleteUsb(WDFREQUEST r, NTSTATUS s, ULONG n) {
    UdecxUrbSetBytesCompleted(r,n);
    UdecxUrbCompleteWithNtStatus(r,s);
}
void CancelRead(WDFQUEUE q, WDFREQUEST r) {
    UNREFERENCED_PARAMETER(q); CompleteUsb(r,STATUS_CANCELLED,0);
}
static void DrainOffline(ADAPTER *a) {
    WDFREQUEST r;
    for(;;) {
        WdfSpinLockAcquire(a->Lock);
        if(!NT_SUCCESS(WdfIoQueueRetrieveNextRequest(a->Pending,&r))) {
            WdfSpinLockRelease(a->Lock); return;
        }
        if(a->CompletingReads++==0) KeClearEvent(&a->ReadsCompleted);
        WdfSpinLockRelease(a->Lock);
        CompleteUsb(r,STATUS_DEVICE_NOT_CONNECTED,0);
        WdfSpinLockAcquire(a->Lock);
        if(--a->CompletingReads==0) KeSetEvent(&a->ReadsCompleted,IO_NO_INCREMENT,FALSE);
        WdfSpinLockRelease(a->Lock);
    }
}
void Watchdog(WDFTIMER timer) {
    ADAPTER *a=GetAdapter(WdfTimerGetParentObject(timer)); BOOLEAN expired=FALSE;
    WdfSpinLockAcquire(a->Lock);
    if(a->Online && ra_lease_expired(a->LastPollMs,KeQueryInterruptTime()/10000)) {
        expired=TRUE; a->Online=FALSE; ra_ring_reset(&a->In); ra_ring_reset(&a->Out);
    }
    WdfSpinLockRelease(a->Lock);
    if(expired) DrainOffline(a);
    WdfTimerStart(timer,WDF_REL_TIMEOUT_IN_MS(1000));
}
static void Pump(ADAPTER *a) {
    WDFREQUEST r;
    PUCHAR p; ULONG n,done; NTSTATUS s;
    for (;;) {
        WdfSpinLockAcquire(a->Lock);
        if (!a->Online || !a->In.count || !NT_SUCCESS(WdfIoQueueRetrieveNextRequest(a->Pending,&r))) {
            WdfSpinLockRelease(a->Lock); return;
        }
        s=UdecxUrbRetrieveBuffer(r,&p,&n); done=0;
        if(NT_SUCCESS(s)) done=ra_ring_read(&a->In,p,n);
        if(a->CompletingReads++==0) KeClearEvent(&a->ReadsCompleted);
        WdfSpinLockRelease(a->Lock);
        CompleteUsb(r,s,done);
        WdfSpinLockAcquire(a->Lock);
        if(--a->CompletingReads==0) KeSetEvent(&a->ReadsCompleted,IO_NO_INCREMENT,FALSE);
        WdfSpinLockRelease(a->Lock);
    }
}
void UsbIo(WDFQUEUE q, WDFREQUEST r, size_t outLength, size_t inLength, ULONG code) {
    ADAPTER *a=GetAdapter(WdfIoQueueGetDevice(q));
    UCHAR ep=GetPipe(q)->Address;
    PUCHAR p; ULONG n,done=0,queued=0; NTSTATUS s;
    UNREFERENCED_PARAMETER(outLength); UNREFERENCED_PARAMETER(inLength);
    if(code!=IOCTL_INTERNAL_USB_SUBMIT_URB) { WdfRequestComplete(r,STATUS_INVALID_DEVICE_REQUEST); return; }
    /* No fabricated vendor/control transfer responses. */
    if(!ep) { UdecxUrbComplete(r,USBD_STATUS_STALL_PID); return; }
    s=UdecxUrbRetrieveBuffer(r,&p,&n);
    if(!NT_SUCCESS(s) || n>RA_CAPACITY) { CompleteUsb(r,STATUS_INVALID_BUFFER_SIZE,0); return; }
    WdfSpinLockAcquire(a->Lock);
    if(!a->Online) s=STATUS_DEVICE_NOT_CONNECTED;
    else if(!(ep&0x80)) {
        s=ra_ring_write(&a->Out,p,n)?STATUS_SUCCESS:STATUS_DEVICE_BUSY;
        if(NT_SUCCESS(s)) done=n;
    } else if(!n) s=STATUS_SUCCESS;
    else {
        WdfIoQueueGetState(a->Pending,&queued,NULL);
        s=queued>=RA_MAX_PENDING?STATUS_DEVICE_BUSY:WdfRequestForwardToIoQueue(r,a->Pending);
        WdfSpinLockRelease(a->Lock);
        if(!NT_SUCCESS(s)) CompleteUsb(r,s,0);
        else Pump(a);
        return;
    }
    WdfSpinLockRelease(a->Lock);
    CompleteUsb(r,s,done);
}
void ResetEndpoint(UDECXUSBENDPOINT ep, WDFREQUEST r) {
    UNREFERENCED_PARAMETER(ep);
    /* Do not report reset semantics we have not implemented. */
    WdfRequestComplete(r,STATUS_NOT_SUPPORTED);
}
void PendingPurged(WDFQUEUE q, WDFCONTEXT context) {
    UNREFERENCED_PARAMETER(q);
    WdfWorkItemEnqueue(GetEndpoint((UDECXUSBENDPOINT)context)->FinishPurge);
}
void FinishPurge(WDFWORKITEM work) {
    UDECXUSBENDPOINT ep=GetPurgeWork(work)->Endpoint;
    ENDPOINT *e=GetEndpoint(ep);
    /* A read already retrieved from Pending is no longer covered by queue
     * purging. Its completion must finish before the UDE purge notification. */
    if(e->Address&0x80) KeWaitForSingleObject(&GetAdapter(e->Device)->ReadsCompleted,
        Executive,KernelMode,FALSE,NULL);
    UdecxUsbEndpointPurgeComplete(ep); /* Required PASSIVE_LEVEL. */
    WdfObjectDereference(ep);
}
void EndpointPurged(WDFQUEUE q, WDFCONTEXT context) {
    UDECXUSBENDPOINT ep=(UDECXUSBENDPOINT)context;
    ENDPOINT *e=GetEndpoint(ep); ADAPTER *a=GetAdapter(e->Device);
    UNREFERENCED_PARAMETER(q);
    if(e->Address&0x80) WdfIoQueuePurge(a->Pending,PendingPurged,ep);
    else WdfWorkItemEnqueue(e->FinishPurge);
}
void PurgeEndpoint(UDECXUSBENDPOINT ep) {
    ENDPOINT *e=GetEndpoint(ep); ADAPTER *a=GetAdapter(e->Device);
    WdfObjectReference(ep);
    WdfSpinLockAcquire(a->Lock);
    if(e->Address&0x80) ra_ring_reset(&a->In);
    else if(e->Address) ra_ring_reset(&a->Out);
    WdfSpinLockRelease(a->Lock);
    WdfIoQueuePurge(e->Queue,EndpointPurged,ep);
}
void StartEndpoint(UDECXUSBENDPOINT ep) {
    ENDPOINT *e=GetEndpoint(ep);
    if(e->Address&0x80) WdfIoQueueStart(GetAdapter(e->Device)->Pending);
    WdfIoQueueStart(e->Queue);
}
static NTSTATUS AddEndpoint(WDFDEVICE d, UDECXUSBDEVICE usb, UCHAR address) {
    PUDECXUSBENDPOINT_INIT init=UdecxUsbSimpleEndpointInitAllocate(usb);
    UDECX_USB_ENDPOINT_CALLBACKS callbacks;
    UDECXUSBENDPOINT ep; WDFQUEUE q; WDF_IO_QUEUE_CONFIG config;
    WDF_WORKITEM_CONFIG work;
    WDF_OBJECT_ATTRIBUTES attrs; NTSTATUS s;
    if(!init) return STATUS_INSUFFICIENT_RESOURCES;
    UdecxUsbEndpointInitSetEndpointAddress(init,address);
    UDECX_USB_ENDPOINT_CALLBACKS_INIT(&callbacks,ResetEndpoint);
    callbacks.EvtUsbEndpointStart=StartEndpoint;
    callbacks.EvtUsbEndpointPurge=PurgeEndpoint;
    UdecxUsbEndpointInitSetCallbacks(init,&callbacks);
    WDF_OBJECT_ATTRIBUTES_INIT_CONTEXT_TYPE(&attrs,ENDPOINT);
    s=UdecxUsbEndpointCreate(&init,&attrs,&ep);
    if(!NT_SUCCESS(s)) { UdecxUsbEndpointInitFree(init); return s; }
    WDF_IO_QUEUE_CONFIG_INIT(&config,WdfIoQueueDispatchSequential);
    config.PowerManaged=WdfFalse; config.EvtIoInternalDeviceControl=UsbIo;
    WDF_OBJECT_ATTRIBUTES_INIT_CONTEXT_TYPE(&attrs,PIPE);
    attrs.SynchronizationScope=WdfSynchronizationScopeNone;
    s=WdfIoQueueCreate(d,&config,&attrs,&q);
    if(!NT_SUCCESS(s)) return s;
    GetPipe(q)->Address=address;
    GetEndpoint(ep)->Device=d; GetEndpoint(ep)->Queue=q; GetEndpoint(ep)->Address=address;
    WDF_WORKITEM_CONFIG_INIT(&work,FinishPurge); work.AutomaticSerialization=FALSE;
    WDF_OBJECT_ATTRIBUTES_INIT_CONTEXT_TYPE(&attrs,PURGE_WORK); attrs.ParentObject=d;
    s=WdfWorkItemCreate(&work,&attrs,&GetEndpoint(ep)->FinishPurge);
    if(!NT_SUCCESS(s)) return s;
    GetPurgeWork(GetEndpoint(ep)->FinishPurge)->Endpoint=ep;
    UdecxUsbEndpointSetWdfIoQueue(ep,q);
    return STATUS_SUCCESS;
}
static NTSTATUS Attach(WDFDEVICE d, PUCHAR profile, ULONG n) {
    ADAPTER *a=GetAdapter(d); UCHAR in,out;
    PUDECXUSBDEVICE_INIT init; UDECX_USB_DEVICE_PLUG_IN_OPTIONS options;
    NTSTATUS s;
    if(!ra_profile_valid(profile,n,&in,&out)) return STATUS_INVALID_PARAMETER;
    /* One child per driver lifetime; reconnect/re-enumeration is a later gate. */
    if(a->Usb) return STATUS_DEVICE_BUSY;
    init=UdecxUsbDeviceInitAllocate(d);
    if(!init) return STATUS_INSUFFICIENT_RESOURCES;
    UdecxUsbDeviceInitSetSpeed(init,UdecxUsbHighSpeed);
    UdecxUsbDeviceInitSetEndpointsType(init,UdecxEndpointTypeSimple);
    s=UdecxUsbDeviceInitAddDescriptor(init,profile,18);
    if(NT_SUCCESS(s)) s=UdecxUsbDeviceInitAddDescriptor(init,profile+18,32);
    if(NT_SUCCESS(s)) s=UdecxUsbDeviceCreate(&init,WDF_NO_OBJECT_ATTRIBUTES,&a->Usb);
    if(init) UdecxUsbDeviceInitFree(init);
    if(!NT_SUCCESS(s)) return s;
    s=AddEndpoint(d,a->Usb,0);
    if(NT_SUCCESS(s)) s=AddEndpoint(d,a->Usb,out);
    if(NT_SUCCESS(s)) s=AddEndpoint(d,a->Usb,in);
    if(!NT_SUCCESS(s)) return s;
    WdfSpinLockAcquire(a->Lock);
    a->LastPollMs=KeQueryInterruptTime()/10000; a->Online=TRUE;
    WdfSpinLockRelease(a->Lock);
    UDECX_USB_DEVICE_PLUG_IN_OPTIONS_INIT(&options); options.Usb20PortNumber=1;
    s=UdecxUsbDevicePlugIn(a->Usb,&options);
    if(!NT_SUCCESS(s)) { WdfSpinLockAcquire(a->Lock); a->Online=FALSE; WdfSpinLockRelease(a->Lock); }
    return s;
}
void BrokerCleanup(WDFFILEOBJECT file) {
    ADAPTER *a=GetAdapter(WdfFileObjectGetDevice(file)); BOOLEAN owned=FALSE;
    WdfSpinLockAcquire(a->Lock);
    if(a->Owner==file) {
        owned=TRUE; a->Online=FALSE; a->Owner=NULL;
        ra_ring_reset(&a->In); ra_ring_reset(&a->Out);
    }
    WdfSpinLockRelease(a->Lock);
    /* Drain rather than issuing a second purge that could replace an endpoint
     * lifecycle callback. Online=false prevents any new deferred reads. */
    if(owned) DrainOffline(a);
}
void BrokerIo(WDFQUEUE q, WDFREQUEST r, size_t outputSize, size_t inputSize, ULONG code) {
    WDFDEVICE d=WdfIoQueueGetDevice(q); ADAPTER *a=GetAdapter(d);
    WDFFILEOBJECT file=WdfRequestGetFileObject(r);
    PUCHAR p=NULL; size_t length=0; ULONG done=0; NTSTATUS s=STATUS_INVALID_DEVICE_REQUEST;
    if(code!=RA_ATTACH && code!=RA_READ && code!=RA_WRITE) {
        if(!UdecxWdfDeviceTryHandleUserIoctl(d,r)) WdfRequestComplete(r,s);
        return;
    }
    if(!file) { WdfRequestComplete(r,STATUS_ACCESS_DENIED); return; }
    if(code==RA_ATTACH) {
        if(inputSize!=50 || outputSize) s=STATUS_INVALID_PARAMETER;
        else {
            s=WdfRequestRetrieveInputBuffer(r,50,(PVOID*)&p,&length);
            if(NT_SUCCESS(s)) {
                WdfSpinLockAcquire(a->Lock);
                if(a->Owner) s=STATUS_DEVICE_BUSY; else a->Owner=file;
                WdfSpinLockRelease(a->Lock);
                if(NT_SUCCESS(s)) {
                    s=Attach(d,p,50);
                    if(!NT_SUCCESS(s)) { WdfSpinLockAcquire(a->Lock); a->Owner=NULL; WdfSpinLockRelease(a->Lock); }
                }
            }
        }
    } else {
        if((code==RA_READ && (inputSize || !outputSize || outputSize>RA_CAPACITY)) ||
           (code==RA_WRITE && (outputSize || !inputSize || inputSize>RA_CAPACITY))) {
            WdfRequestComplete(r,STATUS_INVALID_BUFFER_SIZE); return;
        }
        s=code==RA_READ?WdfRequestRetrieveOutputBuffer(r,1,(PVOID*)&p,&length):WdfRequestRetrieveInputBuffer(r,1,(PVOID*)&p,&length);
        if(NT_SUCCESS(s)) {
            WdfSpinLockAcquire(a->Lock);
            if(a->Owner!=file || !a->Online) s=STATUS_DEVICE_NOT_CONNECTED;
            else {
                a->LastPollMs=KeQueryInterruptTime()/10000;
                if(code==RA_READ) done=ra_ring_read(&a->Out,p,(ULONG)length);
                else s=ra_ring_write(&a->In,p,(ULONG)length)?STATUS_SUCCESS:STATUS_DEVICE_BUSY;
            }
            WdfSpinLockRelease(a->Lock);
            if(code==RA_WRITE && NT_SUCCESS(s)) Pump(a);
        }
    }
    WdfRequestCompleteWithInformation(r,s,done);
}
NTSTATUS Capability(WDFDEVICE d, PGUID type, ULONG size, PVOID buffer, PULONG result) {
    UNREFERENCED_PARAMETER(d); UNREFERENCED_PARAMETER(type); UNREFERENCED_PARAMETER(size); UNREFERENCED_PARAMETER(buffer);
    *result=0; return STATUS_NOT_SUPPORTED;
}
NTSTATUS AddDevice(WDFDRIVER driver, PWDFDEVICE_INIT init) {
    WDFDEVICE d; ADAPTER *a; NTSTATUS s; WDF_OBJECT_ATTRIBUTES attrs,lockAttrs;
    WDF_IO_QUEUE_CONFIG queue; WDFQUEUE broker; WDF_FILEOBJECT_CONFIG file;
    WDF_TIMER_CONFIG timerConfig; WDFTIMER timer;
    UDECX_WDF_DEVICE_CONFIG config;
    DECLARE_CONST_UNICODE_STRING(name,L"\\Device\\RASimUde");
    DECLARE_CONST_UNICODE_STRING(link,L"\\DosDevices\\RASimUde");
    DECLARE_CONST_UNICODE_STRING(sddl,L"D:P(A;;GA;;;SY)(A;;GA;;;BA)");
    UNREFERENCED_PARAMETER(driver);
    s=UdecxInitializeWdfDeviceInit(init); if(!NT_SUCCESS(s)) return s;
    s=WdfDeviceInitAssignName(init,&name); if(!NT_SUCCESS(s)) return s;
    s=WdfDeviceInitAssignSDDLString(init,&sddl); if(!NT_SUCCESS(s)) return s;
    WdfDeviceInitSetCharacteristics(init,FILE_DEVICE_SECURE_OPEN,FALSE);
    WDF_FILEOBJECT_CONFIG_INIT(&file,WDF_NO_EVENT_CALLBACK,WDF_NO_EVENT_CALLBACK,BrokerCleanup);
    WdfDeviceInitSetFileObjectConfig(init,&file,WDF_NO_OBJECT_ATTRIBUTES);
    WDF_OBJECT_ATTRIBUTES_INIT_CONTEXT_TYPE(&attrs,ADAPTER);
    /* Serialize file cleanup with attach/read/write callbacks. Endpoint queues
     * explicitly opt out and protect data using Lock. */
    attrs.SynchronizationScope=WdfSynchronizationScopeDevice;
    attrs.ExecutionLevel=WdfExecutionLevelPassive;
    s=WdfDeviceCreate(&init,&attrs,&d); if(!NT_SUCCESS(s)) return s;
    a=GetAdapter(d);
    KeInitializeEvent(&a->ReadsCompleted,NotificationEvent,TRUE);
    WDF_OBJECT_ATTRIBUTES_INIT(&lockAttrs); lockAttrs.ParentObject=d;
    s=WdfSpinLockCreate(&lockAttrs,&a->Lock); if(!NT_SUCCESS(s)) return s;
    WDF_IO_QUEUE_CONFIG_INIT(&queue,WdfIoQueueDispatchManual);
    queue.PowerManaged=WdfFalse; queue.EvtIoCanceledOnQueue=CancelRead;
    WDF_OBJECT_ATTRIBUTES_INIT(&attrs); attrs.SynchronizationScope=WdfSynchronizationScopeNone;
    s=WdfIoQueueCreate(d,&queue,&attrs,&a->Pending); if(!NT_SUCCESS(s)) return s;
    UDECX_WDF_DEVICE_CONFIG_INIT(&config,Capability);
    config.NumberOfUsb30Ports=0;
    s=UdecxWdfDeviceAddUsbDeviceEmulation(d,&config); if(!NT_SUCCESS(s)) return s;
    s=WdfDeviceCreateDeviceInterface(d,&GUID_DEVINTERFACE_USB_HOST_CONTROLLER,NULL); if(!NT_SUCCESS(s)) return s;
    s=WdfDeviceCreateSymbolicLink(d,&link); if(!NT_SUCCESS(s)) return s;
    WDF_IO_QUEUE_CONFIG_INIT_DEFAULT_QUEUE(&queue,WdfIoQueueDispatchSequential);
    queue.PowerManaged=WdfFalse; queue.EvtIoDeviceControl=BrokerIo;
    WDF_OBJECT_ATTRIBUTES_INIT(&attrs); attrs.ExecutionLevel=WdfExecutionLevelPassive;
    s=WdfIoQueueCreate(d,&queue,&attrs,&broker); if(!NT_SUCCESS(s)) return s;
    WDF_TIMER_CONFIG_INIT(&timerConfig,Watchdog); /* One shot: passive timers cannot be periodic. */
    WDF_OBJECT_ATTRIBUTES_INIT(&attrs); attrs.ParentObject=d; attrs.ExecutionLevel=WdfExecutionLevelPassive;
    s=WdfTimerCreate(&timerConfig,&attrs,&timer);
    if(NT_SUCCESS(s)) WdfTimerStart(timer,WDF_REL_TIMEOUT_IN_MS(1000));
    return s;
}
NTSTATUS DriverEntry(PDRIVER_OBJECT driver, PUNICODE_STRING path) {
    WDF_DRIVER_CONFIG config; WDF_DRIVER_CONFIG_INIT(&config,AddDevice);
    ExInitializeDriverRuntime(DrvRtPoolNxOptIn);
    return WdfDriverCreate(driver,path,WDF_NO_OBJECT_ATTRIBUTES,&config,WDF_NO_HANDLE);
}
