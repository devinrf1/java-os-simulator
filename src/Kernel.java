public class Kernel extends Process implements Device {

    // Scheduler that decides which process runs next
    private final Scheduler scheduler;

    // VFS handles the actual device dispatching
    private final VFS vfs;

    // True means that physical page is in use
    private final boolean[] freeList;

    // Swap file and next page in that file
    private final int swapFileId;
    private int nextSwapPage;

    // Create the scheduler, VFS, wrap startup processes in PCBs, and register them
    public Kernel(UserlandProcess[] startup) {
        vfs = new VFS();
        scheduler = new Scheduler(this);
        freeList = new boolean[1024];

        swapFileId = vfs.Open("file swapfile.bin");
        nextSwapPage = 0;

        if (startup != null) {
            for (UserlandProcess p : startup) {
                if (p == null) {
                    continue;
                }

                PCB pcb = new PCB(p, OS.PriorityType.interactive);
                scheduler.addProcess(pcb);
            }
        }
    }

    // Allow OS to access the scheduler
    public Scheduler getScheduler() {
        return scheduler;
    }

    // Kernel loop that handles one system call at a time
    @Override
    public void main() {
        while (true) {

            // Perform the requested kernel operation
            switch (OS.currentCall) {
                case SwitchProcess -> SwitchProcess();
                case Sleep -> Sleep((int) OS.parameters.get(0));
                case GetPID -> GetPid();
                case GetPIDByName -> OS.retVal = GetPidByName((String) OS.parameters.get(0));
                case Exit -> Exit();
                case CreateProcess ->
                        OS.retVal = CreateProcess((UserlandProcess) OS.parameters.get(0),
                                (OS.PriorityType) OS.parameters.get(1));
                case Open -> OS.retVal = Open((String) OS.parameters.get(0));
                case Close -> Close((int) OS.parameters.get(0));
                case Read -> OS.retVal = Read((int) OS.parameters.get(0), (int) OS.parameters.get(1));
                case Seek -> Seek((int) OS.parameters.get(0), (int) OS.parameters.get(1));
                case Write -> OS.retVal = Write((int) OS.parameters.get(0), (byte[]) OS.parameters.get(1));
                case SendMessage -> SendMessage((KernelMessage) OS.parameters.get(0));
                case WaitForMessage -> WaitForMessage();
                case GetMapping -> GetMapping((int) OS.parameters.get(0));
                case AllocateMemory -> OS.retVal = AllocateMemory((int) OS.parameters.get(0));
                case FreeMemory -> OS.retVal = FreeMemory((int) OS.parameters.get(0), (int) OS.parameters.get(1));
                default -> { }
            }

            // Start the next scheduled user process
            PCB next = scheduler.getCurrentlyRunning();
            if (next != null) {
                next.start();
            }

            // Block the kernel until the next system call wakes it
            this.stop();
        }
    }

    // Ask the scheduler to select the next process
    private void SwitchProcess() {
        scheduler.SwitchProcess();

        // Used by OS.startTheKernel to wait during Startup
        OS.retVal = 0;
    }

    // Put the current process to sleep
    private void Sleep(int duration) {
        scheduler.sleep(duration);
        OS.retVal = 0;
    }

    // Return the pid of the current process
    private void GetPid() {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            OS.retVal = -1;
        } else {
            OS.retVal = current.pid;
        }
    }

    // Return the pid of a process from its name
    private int GetPidByName(String name) {
        return scheduler.getPidByName(name);
    }

    // Exit the current process
    private void Exit() {
        scheduler.Exit();
        OS.retVal = 0;
    }

    // Create a new process and enqueue it
    private int CreateProcess(UserlandProcess up, OS.PriorityType priority) {
        PCB pcb = new PCB(up, priority);
        scheduler.addProcess(pcb);
        return pcb.pid;
    }

    // Copy the message, set the sender, and queue it for the target
    private void SendMessage(KernelMessage km) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null || km == null) {
            return;
        }

        KernelMessage copy = new KernelMessage(km);
        copy.setSenderPid(current.pid);

        PCB target = scheduler.getPCBByPid(copy.getTargetPid());
        if (target == null) {
            return;
        }

        target.addMessage(copy);

        if (scheduler.isWaitingForMessage(copy.getTargetPid())) {
            scheduler.restoreWaitingProcess(copy.getTargetPid());
        }
    }

    // Return a waiting message or block until one arrives
    private void WaitForMessage() {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return;
        }

        if (current.hasMessage()) {
            current.setPendingMessage(current.getNextMessage());
        } else {
            scheduler.waitForMessage();
        }
    }

    // Get a physical page for the requested virtual page
    private void GetMapping(int virtualPageNumber) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return;
        }

        VirtualToPhysicalMapping[] pageTable = current.getPageTable();

        if (virtualPageNumber < 0 || virtualPageNumber >= pageTable.length || pageTable[virtualPageNumber] == null) {
            System.out.println("seg fault");
            scheduler.Exit();
            return;
        }

        VirtualToPhysicalMapping mapping = pageTable[virtualPageNumber];

        // If the page is already in memory, just update the tlb
        if (mapping.physicalPageNumber != -1) {
            Hardware.updateTLB(virtualPageNumber, mapping.physicalPageNumber);
            return;
        }

        int physicalPage = getFreePhysicalPage();

        // If memory is full, steal a page from a random process
        if (physicalPage == -1) {
            physicalPage = stealPhysicalPage();
        }

        if (physicalPage == -1) {
            System.out.println("seg fault");
            scheduler.Exit();
            return;
        }

        mapping.physicalPageNumber = physicalPage;
        freeList[physicalPage] = true;

        // Load from disk if this page was swapped out before
        if (mapping.onDiskPageNumber != -1) {
            vfs.Seek(swapFileId, mapping.onDiskPageNumber * 1024);
            byte[] data = vfs.Read(swapFileId, 1024);
            Hardware.loadPageData(physicalPage, data);
        } else {
            Hardware.clearPage(physicalPage);
        }

        Hardware.updateTLB(virtualPageNumber, physicalPage);
    }

    // Allocate virtual pages only
    private int AllocateMemory(int size) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return -1;
        }

        int pagesNeeded = size / 1024;
        VirtualToPhysicalMapping[] pageTable = current.getPageTable();

        int startVirtualPage = findFirstVirtualHole(pageTable, pagesNeeded);
        if (startVirtualPage == -1) {
            return -1;
        }

        for (int i = 0; i < pagesNeeded; i++) {
            pageTable[startVirtualPage + i] = new VirtualToPhysicalMapping();
        }

        Hardware.clearTLB();
        return startVirtualPage * 1024;
    }

    // Free virtual pages and any physical pages backing them
    private boolean FreeMemory(int pointer, int size) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return false;
        }

        int startVirtualPage = pointer / 1024;
        int pagesToFree = size / 1024;
        VirtualToPhysicalMapping[] pageTable = current.getPageTable();

        if (startVirtualPage < 0 || startVirtualPage + pagesToFree > pageTable.length) {
            return false;
        }

        for (int i = 0; i < pagesToFree; i++) {
            if (pageTable[startVirtualPage + i] == null) {
                return false;
            }
        }

        for (int i = 0; i < pagesToFree; i++) {
            VirtualToPhysicalMapping mapping = pageTable[startVirtualPage + i];

            if (mapping.physicalPageNumber != -1) {
                freeList[mapping.physicalPageNumber] = false;
            }

            pageTable[startVirtualPage + i] = null;
        }

        Hardware.clearTLB();
        return true;
    }

    // Open in kernel space means:
    // find a free per-process user slot, open through VFS, store the VFS id there
    @Override
    public int Open(String s) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return -1;
        }

        int[] openDevices = current.getOpenDevices();
        int userDeviceId = -1;

        for (int i = 0; i < openDevices.length; i++) {
            if (openDevices[i] == -1) {
                userDeviceId = i;
                break;
            }
        }

        if (userDeviceId == -1) {
            return -1;
        }

        int vfsId = vfs.Open(s);
        if (vfsId == -1) {
            return -1;
        }

        openDevices[userDeviceId] = vfsId;
        return userDeviceId;
    }

    // Close translates user id to VFS id, closes it, then frees the user slot
    @Override
    public void Close(int id) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return;
        }

        int vfsId = current.getDeviceId(id);
        if (vfsId == -1) {
            return;
        }

        vfs.Close(vfsId);
        current.setDeviceId(id, -1);
    }

    // Read translates user id to VFS id, then passes through
    @Override
    public byte[] Read(int id, int size) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return new byte[0];
        }

        int vfsId = current.getDeviceId(id);
        if (vfsId == -1) {
            return new byte[0];
        }

        return vfs.Read(vfsId, size);
    }

    // Seek translates user id to VFS id, then passes through
    @Override
    public void Seek(int id, int to) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return;
        }

        int vfsId = current.getDeviceId(id);
        if (vfsId == -1) {
            return;
        }

        vfs.Seek(vfsId, to);
    }

    // Write translates user id to VFS id, then passes through
    @Override
    public int Write(int id, byte[] data) {
        PCB current = scheduler.getCurrentlyRunning();
        if (current == null) {
            return -1;
        }

        int vfsId = current.getDeviceId(id);
        if (vfsId == -1) {
            return -1;
        }

        return vfs.Write(vfsId, data);
    }

    // Close every open device belonging to a PCB
    public void closeAllDevices(PCB pcb) {
        if (pcb == null) {
            return;
        }

        int[] openDevices = pcb.getOpenDevices();
        for (int i = 0; i < openDevices.length; i++) {
            if (openDevices[i] != -1) {
                vfs.Close(openDevices[i]);
                openDevices[i] = -1;
            }
        }
    }

    // Free every mapped page belonging to a PCB
    public void freeAllMemory(PCB pcb) {
        if (pcb == null) {
            return;
        }

        VirtualToPhysicalMapping[] pageTable = pcb.getPageTable();
        for (int i = 0; i < pageTable.length; i++) {
            if (pageTable[i] != null) {
                if (pageTable[i].physicalPageNumber != -1) {
                    freeList[pageTable[i].physicalPageNumber] = false;
                }

                pageTable[i] = null;
            }
        }
    }

    // Find the first contiguous hole in virtual memory
    private int findFirstVirtualHole(VirtualToPhysicalMapping[] pageTable, int pagesNeeded) {
        for (int i = 0; i <= pageTable.length - pagesNeeded; i++) {
            boolean holeFound = true;

            for (int j = 0; j < pagesNeeded; j++) {
                if (pageTable[i + j] != null) {
                    holeFound = false;
                    break;
                }
            }

            if (holeFound) {
                return i;
            }
        }

        return -1;
    }

    // Find one free physical page
    private int getFreePhysicalPage() {
        for (int i = 0; i < freeList.length; i++) {
            if (!freeList[i]) {
                return i;
            }
        }

        return -1;
    }

    // Pick a victim page from a random process and write it to disk
    private int stealPhysicalPage() {
        while (true) {
            PCB victimProcess = scheduler.getRandomProcess();
            if (victimProcess == null) {
                return -1;
            }

            VirtualToPhysicalMapping victimMapping = findVictimPage(victimProcess);
            if (victimMapping == null) {
                continue;
            }

            int physicalPage = victimMapping.physicalPageNumber;

            if (victimMapping.onDiskPageNumber == -1) {
                victimMapping.onDiskPageNumber = nextSwapPage;
                nextSwapPage++;
            }

            byte[] data = Hardware.getPageData(physicalPage);
            vfs.Seek(swapFileId, victimMapping.onDiskPageNumber * 1024);
            vfs.Write(swapFileId, data);

            victimMapping.physicalPageNumber = -1;

            // The victim may be the current process, so discard stale translations
            Hardware.clearTLB();
            return physicalPage;
        }
    }

    // Find one mapped physical page in a process
    private VirtualToPhysicalMapping findVictimPage(PCB pcb) {
        VirtualToPhysicalMapping[] pageTable = pcb.getPageTable();

        for (int i = 0; i < pageTable.length; i++) {
            if (pageTable[i] != null && pageTable[i].physicalPageNumber != -1) {
                return pageTable[i];
            }
        }

        return null;
    }
}
