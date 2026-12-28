import java.util.LinkedList;

public class PCB {

    // Next PID to assign
    private static int nextPid = 1;

    // This process id
    public int pid;

    // Priority used by the scheduler
    private OS.PriorityType priority;

    // The userland process this PCB controls
    private UserlandProcess ulp;

    // The irl time when the process should wake up
    private long wakeTime;

    // Track timeouts so we can demote long-running processes
    private int consecutiveTimeouts;

    // User-visible device ids map to VFS ids here
    private int[] openDevices;

    // Name of this process
    private String name;

    // Messages waiting for this process
    private LinkedList<KernelMessage> messageQueue;

    // Message ready to be returned when a blocked process wakes up
    private KernelMessage pendingMessage;

    // Virtual page mappings for this process
    private VirtualToPhysicalMapping[] pageTable;

    // Store the process, store priority, and assign a PID
    PCB(UserlandProcess up, OS.PriorityType priority) {
        ulp = up;
        this.priority = priority;
        pid = nextPid;
        nextPid++;

        openDevices = new int[10];
        for (int i = 0; i < openDevices.length; i++) {
            openDevices[i] = -1;
        }

        name = ulp.getClass().getSimpleName();
        messageQueue = new LinkedList<KernelMessage>();
        pendingMessage = null;

        pageTable = new VirtualToPhysicalMapping[100];
    }

    // consecutive timeouts accessor
    public int getConsecutiveTimeouts() {
        return consecutiveTimeouts;
    }

    // Name of the wrapped userland process class
    public String getName() {
        return name;
    }

    // Priority accessor
    OS.PriorityType getPriority() {
        return priority;
    }

    // Tell the user process that its time slice is over
    public void requestStop() {
        ulp.requestStop();
    }

    public long getWakeTime() {
        return wakeTime;
    }

    // Stop the user process and wait until it is stopped
    public void stop() {
        ulp.stop();
        while (!ulp.isStopped()) {
            try {
                Thread.sleep(10);
            } catch (Exception e) { }
        }
    }

    // True when the user process thread has finished
    public boolean isDone() {
        return ulp.isDone();
    }

    // Allow the user process to run
    void start() {
        ulp.start();
    }

    public void setWakeTime(long wakeTime) {
        this.wakeTime = wakeTime;
    }

    public void incrementTimeouts() {
        consecutiveTimeouts++;
    }

    public void resetTimeouts() {
        consecutiveTimeouts = 0;
    }

    // Update priority
    public void setPriority(OS.PriorityType newPriority) {
        priority = newPriority;
    }

    // Return the whole device table for this process
    public int[] getOpenDevices() {
        return openDevices;
    }

    // Return one mapped VFS id
    public int getDeviceId(int index) {
        if (index < 0 || index >= openDevices.length) {
            return -1;
        }

        return openDevices[index];
    }

    // Set one mapped VFS id
    public void setDeviceId(int index, int deviceId) {
        if (index < 0 || index >= openDevices.length) {
            return;
        }

        openDevices[index] = deviceId;
    }

    // Add a message to this process queue
    public void addMessage(KernelMessage km) {
        messageQueue.add(km);
    }

    // True when at least one message is waiting
    public boolean hasMessage() {
        return !messageQueue.isEmpty();
    }

    // Remove and return the next waiting message
    public KernelMessage getNextMessage() {
        if (messageQueue.isEmpty()) {
            return null;
        }

        return messageQueue.removeFirst();
    }

    // Store a message for a waking process to return
    public void setPendingMessage(KernelMessage km) {
        pendingMessage = km;
    }

    // Return the pending message and clear it
    public KernelMessage consumePendingMessage() {
        KernelMessage km = pendingMessage;
        pendingMessage = null;
        return km;
    }

    // Return the page table for this process
    public VirtualToPhysicalMapping[] getPageTable() {
        return pageTable;
    }
}