import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;

public class Scheduler {

    // Queues of runnable processes
    private LinkedList<PCB> realtimeProcesses;
    private LinkedList<PCB> interactiveProcesses;
    private LinkedList<PCB> backgroundProcesses;
    private LinkedList<PCB> sleepingProcesses;

    // Processes waiting for a message
    private HashMap<Integer, PCB> waitingForMessage;

    // Lets us find a PCB quickly from a pid
    private HashMap<Integer, PCB> pidMap;

    // Reference back to the kernel for cleanup work
    private Kernel kernel;

    // Timer that simulates a hardware timer interrupt
    private Timer timer;

    // The process the kernel should run next
    private volatile PCB currentlyRunning;

    // Real clock used for Sleep
    private java.time.Clock clock = java.time.Clock.systemDefaultZone();

    // Set up the process lists and the 250ms timer interrupt
    public Scheduler(Kernel kernel) {
        this.kernel = kernel;

        realtimeProcesses = new LinkedList<PCB>();
        interactiveProcesses = new LinkedList<PCB>();
        backgroundProcesses = new LinkedList<PCB>();
        sleepingProcesses = new LinkedList<PCB>();

        waitingForMessage = new HashMap<Integer, PCB>();
        pidMap = new HashMap<Integer, PCB>();

        timer = new Timer();

        // Every 250ms, tell the running process its time slice is over
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                PCB running = currentlyRunning;
                if (running != null) {
                    running.requestStop();
                }
            }
        }, 250, 250);
    }

    // Add a process to the proper priority queue
    public void addProcess(PCB pcb) {
        pidMap.put(pcb.pid, pcb);
        waitingForMessage.remove(pcb.pid);

        if (pcb.getPriority() == OS.PriorityType.realtime) {
            realtimeProcesses.add(pcb);
        } else if (pcb.getPriority() == OS.PriorityType.interactive) {
            interactiveProcesses.add(pcb);
        } else {
            backgroundProcesses.add(pcb);
        }
    }

    // Let the kernel ask who is running
    public PCB getCurrentlyRunning() {
        return currentlyRunning;
    }

    // Find a pcb by pid
    public PCB getPCBByPid(int pid) {
        return pidMap.get(pid);
    }

    // Find the pid of a process from its name
    public int getPidByName(String name) {
        for (PCB pcb : pidMap.values()) {
            if (pcb.getName().equals(name)) {
                return pcb.pid;
            }
        }

        return -1;
    }

    // Return a random process
    public PCB getRandomProcess() {
        if (pidMap.isEmpty()) {
            return null;
        }

        ArrayList<PCB> processes = new ArrayList<PCB>(pidMap.values());
        Random random = new Random();
        return processes.get(random.nextInt(processes.size()));
    }

    // True if a process is currently waiting for a message
    public boolean isWaitingForMessage(int pid) {
        return waitingForMessage.containsKey(pid);
    }

    // Move a waiting process back to its runnable queue
    public void restoreWaitingProcess(int pid) {
        PCB pcb = waitingForMessage.remove(pid);

        if (pcb != null) {
            if (pcb.hasMessage()) {
                pcb.setPendingMessage(pcb.getNextMessage());
            }

            addProcess(pcb);
        }
    }

    // Put the current process into the waiting map
    public void waitForMessage() {
        if (currentlyRunning == null) {
            SwitchProcess();
            return;
        }

        PCB pcb = currentlyRunning;
        waitingForMessage.put(pcb.pid, pcb);
        currentlyRunning = null;
        SwitchProcess();
    }

    // Move the current process as needed, wake sleepers, then pick the next one
    public void SwitchProcess() {

        // Clear the tlb when we switch tasks
        Hardware.clearTLB();

        // irl time when SwitchProcess is called
        long now = clock.millis();

        // Wake up any processes that are past their wake time
        for (int i = sleepingProcesses.size() - 1; i >= 0; i--) {
            PCB pcb = sleepingProcesses.get(i);
            if (pcb.getWakeTime() <= now) {
                sleepingProcesses.remove(i);
                addProcess(pcb);
            }
        }

        if (currentlyRunning != null) {

            // If the process thread ended, do not requeue it
            if (currentlyRunning.isDone()) {
                pidMap.remove(currentlyRunning.pid);
                waitingForMessage.remove(currentlyRunning.pid);
                kernel.closeAllDevices(currentlyRunning);
                kernel.freeAllMemory(currentlyRunning);
            } else {
                // Keep track of how many consecutive timeouts this process has had
                currentlyRunning.incrementTimeouts();

                // More than 5 timeouts in a row, demote if possible
                if (currentlyRunning.getConsecutiveTimeouts() > 5) {
                    if (currentlyRunning.getPriority() == OS.PriorityType.realtime) {
                        currentlyRunning.setPriority(OS.PriorityType.interactive);
                        currentlyRunning.resetTimeouts();
                    } else if (currentlyRunning.getPriority() == OS.PriorityType.interactive) {
                        currentlyRunning.setPriority(OS.PriorityType.background);
                        currentlyRunning.resetTimeouts();
                    }
                }

                // Put the process back on the proper queue
                addProcess(currentlyRunning);
            }
        }

        // Choose the next queue probabilistically
        Random random = new Random();
        int chance = random.nextInt(1, 101);

        if (!realtimeProcesses.isEmpty()) {
            if (chance <= 60) {
                currentlyRunning = realtimeProcesses.removeFirst();
            } else if (chance <= 90) {
                if (!interactiveProcesses.isEmpty()) {
                    currentlyRunning = interactiveProcesses.removeFirst();
                } else if (!backgroundProcesses.isEmpty()) {
                    currentlyRunning = backgroundProcesses.removeFirst();
                } else {
                    currentlyRunning = realtimeProcesses.removeFirst();
                }
            } else {
                if (!backgroundProcesses.isEmpty()) {
                    currentlyRunning = backgroundProcesses.removeFirst();
                } else if (!interactiveProcesses.isEmpty()) {
                    currentlyRunning = interactiveProcesses.removeFirst();
                } else {
                    currentlyRunning = realtimeProcesses.removeFirst();
                }
            }
        } else if (!interactiveProcesses.isEmpty()) {
            if (chance <= 75) {
                currentlyRunning = interactiveProcesses.removeFirst();
            } else {
                if (!backgroundProcesses.isEmpty()) {
                    currentlyRunning = backgroundProcesses.removeFirst();
                } else {
                    currentlyRunning = interactiveProcesses.removeFirst();
                }
            }
        } else {
            if (!backgroundProcesses.isEmpty()) {
                currentlyRunning = backgroundProcesses.removeFirst();
            } else {
                currentlyRunning = null;
            }
        }
    }

    // Put the current process to sleep and pick a different one
    public void sleep(int sleepDuration) {
        if (currentlyRunning == null) {
            SwitchProcess();
            return;
        }

        long wakeTime = clock.millis() + sleepDuration;
        PCB pcb = currentlyRunning;

        // Sleeping should not count as a timeout
        pcb.resetTimeouts();

        pcb.setWakeTime(wakeTime);
        sleepingProcesses.add(pcb);
        currentlyRunning = null;

        SwitchProcess();
    }

    // Remove the current process permanently and free its devices and memory
    public void Exit() {
        if (currentlyRunning != null) {
            pidMap.remove(currentlyRunning.pid);
            waitingForMessage.remove(currentlyRunning.pid);
            kernel.closeAllDevices(currentlyRunning);
            kernel.freeAllMemory(currentlyRunning);
            currentlyRunning = null;
        }

        SwitchProcess();
    }
}
