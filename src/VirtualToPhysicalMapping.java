public class VirtualToPhysicalMapping {

    // Physical page backing this virtual page
    public int physicalPageNumber;

    // Page number inside the swap file
    public int onDiskPageNumber;

    // Start with no physical page and no disk page
    public VirtualToPhysicalMapping() {
        physicalPageNumber = -1;
        onDiskPageNumber = -1;
    }
}