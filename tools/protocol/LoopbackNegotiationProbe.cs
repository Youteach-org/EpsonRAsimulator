// Compile x86 with /link:<installed Interop.WBProxy70Lib.dll>.
// Run under an external total timeout. Only loopback:11003 is allowed.
// Read-only by default. --run-source-program runs only the owned fixture on the isolated JVM host.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;

class LoopbackNegotiationProbe {
    static int FirstTaskState(IWBPController23 controller) {
        object value;
        if (controller.SpelGetAllTaskStates2(out value) != 0) return -1;
        byte[] bytes = value as byte[];
        return bytes != null && bytes.Length == 59*87 ? bytes[73] : -1;
    }
    [STAThread] static int Main(string[] args) {
        bool expectWaitingTask = Array.IndexOf(args, "--expect-waiting-task") >= 0;
        bool runSourceProgram = Array.IndexOf(args, "--run-source-program") >= 0;
        bool uploadFile = runSourceProgram || Array.IndexOf(args, "--upload-file") >= 0;
        object instance = null;
        IWBPController23 controller = null;
        try {
            instance = Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller = (IWBPController23)instance;
            string name, mac;
            int connected = controller.SpelConnectETH3("", "127.0.0.1", 2, 524289, 1538559, 11003, 1, out name, out mac);
            // This zero alone does NOT establish a valid controller handshake.
            Console.WriteLine("ConnectETH3 result=" + connected + " (not proof of negotiation)");
            bool ownPasswordSettingsEmpty = true;
            foreach (int slot in new[] { 2, 0 }) {
                string configuredValue;
                int settingResult = controller.SpelGetPassWord(slot, out configuredValue);
                bool empty = configuredValue == String.Empty;
                Console.WriteLine("SIMULATOR_PASSWORD_SETTING slot=" + slot + " result=" + settingResult + " empty=" + empty);
                ownPasswordSettingsEmpty &= settingResult == 0 && empty;
            }
            int softwareOptionCount;
            object softwareOptionValues;
            int softwareOptionsResult = controller.SpelGetSWOptions(out softwareOptionCount, out softwareOptionValues);
            var softwareOptions = softwareOptionValues as int[];
            bool noSoftwareExtensions = softwareOptionsResult == 0 && softwareOptionCount == 0 &&
                softwareOptions != null && softwareOptions.Length == 0;
            Console.WriteLine("SOFTWARE_OPTIONS result=" + softwareOptionsResult + " empty=" + noSoftwareExtensions);
            int runningCount;
            object runningTaskValues, allTaskValues;
            int runningResult = controller.SpelGetRunningTaskStates2(out runningCount, out runningTaskValues);
            int allTasksResult = controller.SpelGetAllTaskStates2(out allTaskValues);
            var runningTasks = runningTaskValues as byte[];
            var allTasks = allTaskValues as byte[];
            bool idleTasksValid = runningResult == 0 && runningCount == (expectWaitingTask ? 1 : 0) && runningTasks != null && runningTasks.Length == (expectWaitingTask ? 87 : 0) &&
                allTasksResult == 0 && allTasks != null && allTasks.Length == 59*87;
            if (idleTasksValid) for(int i=0;i<59;i++) {
                int slot = i<32 ? i+1 : i<48 ? i-32+65 : i-48+257;
                bool waitingSlot = expectWaitingTask && i == 0;
                string expectedName = waitingSlot ? "Native waiting task" : "";
                string actualName = System.Text.Encoding.ASCII.GetString(allTasks,i*87,65).TrimEnd('\0');
                idleTasksValid &= actualName == expectedName && allTasks[i*87+73] == (waitingSlot ? 10 : 0) && BitConverter.ToInt32(allTasks,i*87+69) == slot;
            }
            if (idleTasksValid && expectWaitingTask) {
                idleTasksValid &= runningTasks[73] == 10 && BitConverter.ToInt32(runningTasks,69) == 1;
                DateTime.FromFileTimeUtc(BitConverter.ToInt64(runningTasks,75)); // GUI decoding must accept the unspecified timestamp
            }
            Console.WriteLine("TASKS runningResult=" + runningResult + " allResult=" + allTasksResult + " waitingFixture=" + expectWaitingTask + " tableValid=" + idleTasksValid);
            bool drivesValid = true;
            for (int drive = 1; drive <= 4; drive++) {
                bool installed;
                int amplifiers;
                int driveResult = controller.SpelGetDriveUnit(drive, out installed, out amplifiers);
                drivesValid &= driveResult == 0 && installed == (drive == 1) && amplifiers == (drive == 1 ? 63 : 0);
            }
            Console.WriteLine("DRIVES oneSixAxisSimulatedUnit=" + drivesValid);
            int hardwareCount, controlDevice;
            object hardwareValues;
            int hardwareResult = controller.SpelGetHWOptions(out hardwareCount, out hardwareValues);
            var hardware = hardwareValues as int[];
            int controlResult = controller.SpelGetConsoleDev(out controlDevice);
            bool hardwareControlValid = hardwareResult == 0 && hardwareCount == 1 && hardware != null && hardware.Length == 1 && hardware[0] == 0 &&
                controlResult == 0 && controlDevice == 0;
            Console.WriteLine("HARDWARE_CONTROL virtualStandardIoAndPc=" + hardwareControlValid);
            string actualMac, typeName;
            int kind;
            int macResult = controller.SpelGetMacAddress2(out actualMac);
            int kindResult = controller.SpelGetControllerType(out kind);
            int nameResult = controller.SpelGetControllerTypeName(out typeName);
            Console.WriteLine("MAC result=" + macResult + " value=" + actualMac);
            Console.WriteLine("TYPE result=" + kindResult + " value=" + kind);
            Console.WriteLine("TYPE_NAME result=" + nameResult + " value=" + typeName);
            string model, robotName, robotSerial;
            int family, robotType;
            bool additionalAxes;
            object jointTypes, preferences;
            int robotResult = controller.SpelGetManipulator3(1, out model, out robotName, out robotSerial,
                out family, out robotType, out jointTypes, out additionalAxes);
            int preferencesResult = controller.SpelGetController8(out preferences);
            Console.WriteLine("ROBOT result=" + robotResult + " model=" + model + " name=" + robotName +
                " serial=" + robotSerial + " family=" + family + " type=" + robotType + " extraAxes=" + additionalAxes);
            var flags = preferences as int[];
            var axes = jointTypes as int[];
            Console.WriteLine("PREFERENCES result=" + preferencesResult + " count=" + (flags == null ? 0 : flags.Length));
            bool axesValid = axes != null && axes.Length >= 6;
            if (axesValid) for (int i=0; i<6; i++) axesValid &= axes[i] == 65537+i;
            object status;
            int statusResult = controller.SpelGetControllerState(out status);
            var statusBytes = status as byte[];
            bool statusValid = statusResult == 0 && statusBytes != null && statusBytes.Length == 32 &&
                BitConverter.ToUInt32(statusBytes, 0) == 0x08 && BitConverter.ToUInt16(statusBytes, 8) == 3 &&
                BitConverter.ToUInt16(statusBytes, 22) == 0;
            Console.WriteLine("STATE result=" + statusResult + " validSubset=" + statusValid);
            string minimumGui;
            int minimumResult = controller.SpelGetMinimumGuiVer(out minimumGui);
            Console.WriteLine("MINIMUM_GUI result=" + minimumResult + " value=" + minimumGui);
            string version;
            int result = controller.SpelGetControllerVer(out version);
            Console.WriteLine("GetControllerVer result=" + result + " version=" + version);
            // Run the installed GUI's pure version comparison, without creating
            // ecCore/CController, opening a project, or overriding any setting.
            var controls = System.Reflection.Assembly.LoadFrom(@"C:\EpsonRC70\exe\erc70Controls.dll");
            var compare = controls.GetType("ecControls.Utils").GetMethod("CompareVersions",
                System.Reflection.BindingFlags.Public | System.Reflection.BindingFlags.NonPublic | System.Reflection.BindingFlags.Static,
                null, new Type[] { typeof(string), typeof(string) }, null);
            bool previousVersionRejected = false;
            if (compare != null) {
                try { compare.Invoke(null, new object[] { "RA.SIMULATION.0.1", "7.0.0.0" }); }
                catch (System.Reflection.TargetInvocationException error) {
                    previousVersionRejected = error.InnerException is FormatException;
                }
            }
            Console.WriteLine("PREVIOUS_VERSION_FORMAT_REJECTED=" + previousVersionRejected);
            bool guiVersionChecks = previousVersionRejected && compare != null &&
                (int)compare.Invoke(null, new object[] { version, "7.0.0.0" }) >= 0 &&
                String.Compare("7.5.3", minimumGui) >= 0;
            Console.WriteLine("GUI_VERSION_CHECKS=" + guiVersionChecks);
            bool uploadValid = true;
            if (uploadFile) {
                bool changed;
                int uploadResult = controller.SpelImportFile(
                    System.IO.Path.GetFullPath(@".work\NativeProgramProbe.prg"),
                    @"\Mounted Volume\Project\NativeProgramProbe.prg", out changed);
                uploadValid = uploadResult == 0;
                Console.WriteLine("SOURCE_UPLOAD result=" + uploadResult);
            }
            bool programValid = true;
            if (runSourceProgram && uploadValid) {
                int opened = controller.SpelOpenProject();
                bool isOpen;
                programValid = opened == 0 && controller.SpelIsProjectOpened(out isOpen) == 0 && isOpen;
                Console.WriteLine("SOURCE_PROJECT openResult=" + opened + " valid=" + programValid);
                if (programValid) {
                    programValid = controller.SpelStartTask("main") == 0 && FirstTaskState(controller) == 10;
                    programValid &= controller.SpelHaltTask(1) == 0 && FirstTaskState(controller) == 5;
                    programValid &= controller.SpelResumeTask(1) == 0;
                    var deadline = DateTime.UtcNow.AddSeconds(3);
                    int taskState;
                    do {
                        taskState = FirstTaskState(controller);
                        if (taskState == 3 || taskState < 0) break;
                        System.Threading.Thread.Sleep(40);
                    } while (DateTime.UtcNow < deadline);
                    programValid &= taskState == 3;
                    programValid &= controller.SpelStartTask("main") == 0 && controller.SpelAbortTask(1) == 0 && FirstTaskState(controller) == 2;
                    Console.WriteLine("SOURCE_EXECUTION waitHaltResumeFinishAbort=" + programValid);
                }
            }
            return programValid && uploadValid && hardwareControlValid && drivesValid && idleTasksValid && noSoftwareExtensions && ownPasswordSettingsEmpty && guiVersionChecks && result == 0 && version == "7.0.0.0" && minimumResult == 0 && minimumGui == "7.5.3" && macResult == 0 &&
                actualMac.TrimEnd('\0').Replace(":", "").Replace("-", "") == "020000000001" &&
                kindResult == 0 && kind == 6 && nameResult == 0 && typeName == "Virtual" &&
                robotResult == 0 && model == "C4-A601S" && robotSerial == "RA-SIM-0001" &&
                statusValid && family == 5 && robotType == 5 && !additionalAxes && axesValid &&
                preferencesResult == 0 && flags != null && flags.Length == 22 && flags[2] == 1 && flags[6] == 1 ? 0 : 1;
        } catch (Exception error) {
            Console.Error.WriteLine(error.GetType().Name + ": " + error.Message);
            return 2;
        } finally {
            if (controller != null) {
                try { controller.SpelDisconnect(); } catch { }
            }
            if (instance != null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
