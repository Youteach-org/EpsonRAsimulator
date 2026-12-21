#ifndef RA_BRIDGE_CORE_H
#define RA_BRIDGE_CORE_H
#include <string.h>

/* No OS dependencies: tested in user mode and compiled unchanged into the driver.
 * Caller must serialize access. Writes are atomic and never overwrite unread data. */
#define RA_CAPACITY 65536u
enum { RA_IDLE, RA_ATTACHING, RA_ONLINE, RA_RETIRING, RA_FAILED };
typedef struct { unsigned int phase; } RA_SESSION;
static int ra_session_begin(RA_SESSION *s) { if(s->phase!=RA_IDLE) return 0; s->phase=RA_ATTACHING;return 1; }
static int ra_session_online(RA_SESSION *s) { if(s->phase!=RA_ATTACHING) return 0;s->phase=RA_ONLINE;return 1; }
static int ra_session_retire(RA_SESSION *s) { if(s->phase!=RA_ONLINE) return 0;s->phase=RA_RETIRING;return 1; }
static void ra_session_retired(RA_SESSION *s,int success) { if(s->phase==RA_RETIRING) s->phase=success?RA_IDLE:RA_FAILED; }
static void ra_session_failed(RA_SESSION *s) { s->phase=RA_FAILED; }
static int ra_lease_expired(unsigned long long last, unsigned long long now) {
    return now-last>=5000u;
}
typedef struct { unsigned int head, count; unsigned char bytes[RA_CAPACITY]; } RA_RING;
static void ra_ring_reset(RA_RING *r) { r->head=0; r->count=0; }
static int ra_ring_write(RA_RING *r, const unsigned char *p, unsigned int n) {
    unsigned int tail,first;
    if (n > RA_CAPACITY-r->count) return 0;
    if(!n) return 1;
    tail=(r->head+r->count)%RA_CAPACITY;
    first=RA_CAPACITY-tail; if(first>n) first=n;
    memcpy(r->bytes+tail,p,first);
    if(first<n) memcpy(r->bytes,p+first,n-first);
    r->count+=n; return 1;
}
static unsigned int ra_ring_read(RA_RING *r, unsigned char *p, unsigned int n) {
    unsigned int first;
    if (n>r->count) n=r->count;
    if(!n) return 0;
    first=RA_CAPACITY-r->head; if(first>n) first=n;
    memcpy(p,r->bytes+r->head,first);
    if(first<n) memcpy(p+first,r->bytes,n-first);
    r->head=(r->head+n)%RA_CAPACITY; r->count-=n; return n;
}

/* Deliberately narrow supported profile: USB 2 high speed, no strings, one
 * configuration/interface/alternate, exactly one bulk IN and one bulk OUT.
 * These are capability checks, NOT proof of Epson compatibility. No default VID. */
static int ra_profile_valid(const unsigned char *p, unsigned int n,
                            unsigned char *in, unsigned char *out) {
    unsigned int i;
    unsigned char a=0,b=0;
    if (n!=50 || p[0]!=18 || p[1]!=1 || p[2]!=0 || p[3]!=2 || p[7]!=64 ||
        p[14] || p[15] || p[16] || p[17]!=1 || !(p[8]|p[9]) || !(p[10]|p[11])) return 0;
    if (p[18]!=9 || p[19]!=2 || p[20]!=32 || p[21] || p[22]!=1 || p[23]!=1 ||
        p[24] || (p[25]!=0x80 && p[25]!=0xc0) || p[26]>250) return 0;
    if (p[27]!=9 || p[28]!=4 || p[29] || p[30] || p[31]!=2 || p[35]) return 0;
    for(i=36;i<50;i+=7) {
        unsigned char ep=p[i+2];
        if(p[i]!=7 || p[i+1]!=5 || p[i+3]!=2 || p[i+4]!=0 || p[i+5]!=2 ||
           p[i+6] || (ep&0x70) || !(ep&15)) return 0;
        if(ep&0x80) { if(a) return 0; a=ep; }
        else { if(b) return 0; b=ep; }
    }
    if(!a || !b) return 0;
    *in=a; *out=b; return 1;
}
#endif
