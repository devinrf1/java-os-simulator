public class Main {

    // Start the OS with the memory demo and idle process
    public static void main(String[] args) {
        OS.Startup(new UserlandProcess[] {
                new MemoryDemo(),
                new IdleProcess()
        });
    }
}
