import java.util.ArrayList;
import java.util.List;

public class OS {

    // The single kernel instance
    private static Kernel ki;

    // Shared call parameters and return value
    public static List<Object> parameters = new ArrayList<>();
    public static volatile Object retVal;

    // Supported system calls
    public enum CallType {
        SwitchProcess, SendMessage, Open, Close, Read, Seek, Write, GetMapping, CreateProcess, Sleep,
        GetPID, AllocateMemory, FreeMemory, GetPIDByName, WaitForMessage, Exit
    }

    // The current call requested by userland
    public static CallType currentCall;

    // Start the kernel, then stop the running process if one exists
    private static void startTheKernel() {
        retVal = null;

        // Save the caller before the kernel can select a different process
        PCB running = ki.getScheduler().getCurrentlyRunning();

        // Wake the kernel
        ki.start();

        // If a process is running, stop it so the kernel can run alone
        if (running != null) {
            running.stop();
        } else {
            // During Startup there is no current process, so wait for the kernel to set retVal
            while (retVal == null) {
                try {
                    Thread.sleep(10);
                } catch (Exception e) { }
            }
        }
    }

    // Request a process switch
    public static void switchProcess() {
        parameters.clear();
        currentCall = CallType.SwitchProcess;
        startTheKernel();
    }

    // Create the kernel once and start the first scheduling cycle
    public static void Startup(UserlandProcess[] init) {
        ki = new Kernel(init);
        switchProcess();
    }

    // Priority levels used by the scheduler
    public enum PriorityType { realtime, interactive, background }

    // Create a new process
    public static int CreateProcess(UserlandProcess up, PriorityType priority) {
        parameters.clear();
        parameters.add(up);
        parameters.add(priority);
        currentCall = CallType.CreateProcess;
        startTheKernel();
        return (int) retVal;
    }

    // Return the pid of the current process
    public static int GetPID() {
        parameters.clear();
        currentCall = CallType.GetPID;
        startTheKernel();
        return (int) retVal;
    }

    // Return the pid of a process by name
    public static int GetPidByName(String name) {
        parameters.clear();
        parameters.add(name);
        currentCall = CallType.GetPIDByName;
        startTheKernel();
        return (int) retVal;
    }

    // Exit the current process
    public static void Exit() {
        parameters.clear();
        currentCall = CallType.Exit;
        startTheKernel();
    }

    // Sleep the current process
    public static void Sleep(int mills) {
        parameters.clear();
        parameters.add(mills);
        currentCall = CallType.Sleep;
        startTheKernel();
    }

    // Device bridge methods
    public static int Open(String s) {
        parameters.clear();
        parameters.add(s);
        currentCall = CallType.Open;
        startTheKernel();
        return (int) retVal;
    }

    public static void Close(int id) {
        parameters.clear();
        parameters.add(id);
        currentCall = CallType.Close;
        startTheKernel();
    }

    public static byte[] Read(int id, int size) {
        parameters.clear();
        parameters.add(id);
        parameters.add(size);
        currentCall = CallType.Read;
        startTheKernel();
        return (byte[]) retVal;
    }

    public static void Seek(int id, int to) {
        parameters.clear();
        parameters.add(id);
        parameters.add(to);
        currentCall = CallType.Seek;
        startTheKernel();
    }

    public static int Write(int id, byte[] data) {
        parameters.clear();
        parameters.add(id);
        parameters.add(data);
        currentCall = CallType.Write;
        startTheKernel();
        return (int) retVal;
    }

    // Send a message to another process
    public static void SendMessage(KernelMessage km) {
        parameters.clear();
        parameters.add(km);
        currentCall = CallType.SendMessage;
        startTheKernel();
    }

    // Return the next message or wait until one arrives
    public static KernelMessage WaitForMessage() {
        PCB me = ki.getScheduler().getCurrentlyRunning();

        parameters.clear();
        currentCall = CallType.WaitForMessage;
        startTheKernel();

        if (me == null) {
            return null;
        }

        return me.consumePendingMessage();
    }

    // Ask the kernel to load a tlb mapping
    public static void GetMapping(int virtualPage) {
        parameters.clear();
        parameters.add(virtualPage);
        currentCall = CallType.GetMapping;
        startTheKernel();
    }

    // Allocate memory in page-sized chunks
    public static int AllocateMemory(int size) {
        if (size <= 0 || size % 1024 != 0) {
            return -1;
        }

        parameters.clear();
        parameters.add(size);
        currentCall = CallType.AllocateMemory;
        startTheKernel();
        return (int) retVal;
    }

    // Free memory in page-sized chunks
    public static boolean FreeMemory(int pointer, int size) {
        if (pointer < 0 || pointer % 1024 != 0 || size <= 0 || size % 1024 != 0) {
            return false;
        }

        parameters.clear();
        parameters.add(pointer);
        parameters.add(size);
        currentCall = CallType.FreeMemory;
        startTheKernel();
        return (boolean) retVal;
    }
}
