# Java Operating System Simulator

A Java simulation of operating system concepts, completed for ICSI 412 at the University at Albany. It runs inside the JVM and models processes, scheduling, devices, messages, and virtual memory.

## Course background

This project was built from a course-provided skeleton across six assignments. The course defined the architecture, system-call APIs, scheduling rules, and memory model. The implementation follows that design.

The starter structure included the process, OS, kernel, and PCB classes, along with the idle process. The `Device` interface follows the API given in the device assignment. The Hello/Goodbye examples and memory-pressure demo follow examples requested or suggested in the assignments. These parts are retained so the completed simulator can run as a standalone project.

## Features

- Cooperative process switching using Java threads and semaphores, with a 250 ms timer.
- Realtime, interactive, and background scheduling queues, priority demotion, and sleeping processes.
- File and random devices accessed through a virtual file system and per-process device IDs.
- Message passing with sender/recipient PIDs, copied message data, and blocking receives.
- 1 MiB of simulated physical memory, 1 KiB pages, and a two-entry TLB.
- Up to 100 virtual pages per process, allocated on demand, with page eviction to a swap file.

## Build and run

Use **JDK 21**. The project has been compiled and run with Java 21 and uses only the Java standard library.

Open a terminal in the directory containing this README and `src`. Check that both commands are available:

```text
java -version
javac -version
```

Compile and start the demo from that directory:

```text
javac --release 21 -d out src/*.java
java -cp out Main
```

The commands work in PowerShell, Command Prompt, and a Unix shell. Compiled classes go into `out/`.

## What the demo shows

`Main` starts the existing memory demo and an idle process. Processes A and B use the same virtual address but store different values. Twelve Piggy processes each touch 100 pages, creating memory pressure beyond the 1,024 physical pages available.

Look for these values in the output:

```text
A read = 11
B read = 22
A reread = 11
B reread = 22
```

For each Piggy numbered 1 through 12, `first`, `last`, and `reread first` should match its number. For example:

```text
Piggy 3 first = 3
Piggy 3 last = 3
Piggy 3 reread first = 3
```

Output order and timing vary because scheduling and victim selection are randomized. Allow about a minute for all rereads. The program creates `swapfile.bin` in the working directory; it is ignored by Git and can be deleted after stopping the program.

**Press Ctrl+C to stop the simulator.** The idle process continues after the demo processes finish, so the terminal does not return to a prompt by itself.

## Source layout

| Files in `src/` | Purpose |
| --- | --- |
| `Main.java`, `MemoryDemo.java` | Demo entry point and memory demo processes |
| `Process.java`, `UserlandProcess.java`, `PCB.java` | Simulated processes and their state |
| `OS.java`, `Kernel.java`, `Scheduler.java` | System-call bridge, kernel operations, and scheduling |
| `Device.java`, `VFS.java`, `FakeFileSystem.java`, `RandomDevice.java` | Device interface and implementations |
| `KernelMessage.java` | Message contents and copying |
| `Hardware.java`, `VirtualToPhysicalMapping.java` | Simulated memory, TLB, and page mappings |
| `IdleProcess.java`, `HelloWorld.java`, `GoodbyeWorld.java` | Idle process and introductory scheduling examples |

## Scope

This is an educational simulator running within one JVM. Process separation and hardware are simulated. Scheduling is cooperative: long-running user processes must call `cooperate()` to allow timer-requested switches. User processes finish by calling `OS.Exit()`, which removes them from scheduling; their backing Java threads remain blocked until the JVM stops. Keep an idle process available so sleeping processes can be scheduled again.

The included demo focuses on memory. Device access and messaging are implemented in the source but do not have separate command-line demos. As specified in the virtual-memory assignment, freed swap-file slots are not reused during a run.
