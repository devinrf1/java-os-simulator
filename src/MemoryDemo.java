public class MemoryDemo extends UserlandProcess {

    public void main() {
        System.out.println("Virtual memory demo start");

        OS.CreateProcess(new MemoryProcessA(), OS.PriorityType.interactive);
        OS.CreateProcess(new MemoryProcessB(), OS.PriorityType.interactive);

        // 12 piggies * 100 pages each = 1200 pages, which is more than physical memory
        for (int i = 0; i < 12; i++) {
            OS.CreateProcess(new Piggy(i + 1, (byte) (i + 1)), OS.PriorityType.background);
        }

        OS.Exit();
    }
}

class MemoryProcessA extends UserlandProcess {

    public void main() {
        int block = OS.AllocateMemory(1024);
        System.out.println("A block = " + block);

        Hardware.Write(block, (byte) 11);
        System.out.println("A read = " + Hardware.Read(block));

        // Let the piggies fill memory and force swapping
        OS.Sleep(4000);

        System.out.println("A reread = " + Hardware.Read(block));
        OS.Exit();
    }
}

class MemoryProcessB extends UserlandProcess {

    public void main() {
        int block = OS.AllocateMemory(1024);
        System.out.println("B block = " + block);

        Hardware.Write(block, (byte) 22);
        System.out.println("B read = " + Hardware.Read(block));

        // Let the piggies fill memory and force swapping
        OS.Sleep(4000);

        System.out.println("B reread = " + Hardware.Read(block));
        OS.Exit();
    }
}

class Piggy extends UserlandProcess {

    private int number;
    private byte value;

    public Piggy(int number, byte value) {
        this.number = number;
        this.value = value;
    }

    public void main() {
        int base = OS.AllocateMemory(100 * 1024);
        System.out.println("Piggy " + number + " base = " + base);

        // Touch every page so it really gets used
        for (int i = 0; i < 100; i++) {
            Hardware.Write(base + i * 1024, value);
        }

        System.out.println("Piggy " + number + " first = " + Hardware.Read(base));
        System.out.println("Piggy " + number + " last = " + Hardware.Read(base + 99 * 1024));

        // Stay alive so the memory pressure remains
        OS.Sleep(3000);

        System.out.println("Piggy " + number + " reread first = " + Hardware.Read(base));
        OS.Exit();
    }
}
