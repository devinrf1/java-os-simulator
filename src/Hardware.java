public class Hardware {

    // Size of one page in bytes
    private static final int PAGE_SIZE = 1024;

    // Total simulated physical memory
    private static final int MEMORY_SIZE = 1024 * 1024;

    // Simulated physical memory
    private static byte[] memory = new byte[MEMORY_SIZE];

    // Two-entry tlb: [entry][0] = virtual page, [entry][1] = physical page
    private static int[][] tlb = new int[2][2];

    static {
        clearTLB();
    }

    // Read one byte from virtual memory
    public static byte Read(int address) {
        int physicalAddress = translate(address);
        return memory[physicalAddress];
    }

    // Write one byte to virtual memory
    public static void Write(int address, byte value) {
        int physicalAddress = translate(address);
        memory[physicalAddress] = value;
    }

    // Clear all tlb entries
    public static void clearTLB() {
        for (int i = 0; i < tlb.length; i++) {
            tlb[i][0] = -1;
            tlb[i][1] = -1;
        }
    }

    // Put a virtual to physical mapping into one random tlb slot
    public static void updateTLB(int virtualPage, int physicalPage) {
        int slot = (int) (Math.random() * 2);
        tlb[slot][0] = virtualPage;
        tlb[slot][1] = physicalPage;
    }

    // Copy one physical page out of memory
    public static byte[] getPageData(int physicalPage) {
        byte[] data = new byte[PAGE_SIZE];
        int start = physicalPage * PAGE_SIZE;

        for (int i = 0; i < PAGE_SIZE; i++) {
            data[i] = memory[start + i];
        }

        return data;
    }

    // Load one physical page into memory
    public static void loadPageData(int physicalPage, byte[] data) {
        int start = physicalPage * PAGE_SIZE;

        for (int i = 0; i < PAGE_SIZE; i++) {
            if (data != null && i < data.length) {
                memory[start + i] = data[i];
            } else {
                memory[start + i] = 0;
            }
        }
    }

    // Fill a physical page with zeroes
    public static void clearPage(int physicalPage) {
        int start = physicalPage * PAGE_SIZE;

        for (int i = 0; i < PAGE_SIZE; i++) {
            memory[start + i] = 0;
        }
    }

    // Convert a virtual address into a physical address
    private static int translate(int address) {
        if (address < 0) {
            OS.GetMapping(-1);
            return 0;
        }

        int virtualPage = address / PAGE_SIZE;
        int pageOffset = address % PAGE_SIZE;

        int physicalPage = findPhysicalPage(virtualPage);

        // If the mapping is not in the tlb, ask the kernel for it
        if (physicalPage == -1) {
            OS.GetMapping(virtualPage);
            physicalPage = findPhysicalPage(virtualPage);
        }

        // If the process was killed, we will never really continue
        if (physicalPage == -1) {
            return 0;
        }

        return physicalPage * PAGE_SIZE + pageOffset;
    }

    // Look through the tlb for a mapping
    private static int findPhysicalPage(int virtualPage) {
        for (int i = 0; i < tlb.length; i++) {
            if (tlb[i][0] == virtualPage) {
                return tlb[i][1];
            }
        }

        return -1;
    }
}