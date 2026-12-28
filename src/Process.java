import java.util.concurrent.Semaphore;

public abstract class Process implements Runnable {

    // Backing Java thread for this process
    protected Thread thread;

    // Semaphore used to block and resume this process
    protected Semaphore semaphore;

    // Set when the scheduler says the time slice is over
    protected volatile boolean stopRequested;

    // Create the thread and start it in a blocked state
    public Process() {
        semaphore = new Semaphore(0);
        stopRequested = false;

        thread = new Thread(this);
        thread.start();
    }

    // Called by the scheduler timer to request a cooperative stop
    public void requestStop() {
        stopRequested = true;
    }

    // Program body for this process
    public abstract void main();

    // True when the process is blocked on its semaphore
    public boolean isStopped() {
        return semaphore.availablePermits() == 0;
    }

    // True when the thread has exited
    public boolean isDone() {
        return !thread.isAlive();
    }

    // Allow the process to run by releasing the semaphore
    public void start() {
        semaphore.release();
    }

    // Block the process by acquiring the semaphore
    public void stop() {
        try {
            semaphore.acquire();
        } catch (InterruptedException e) { }
    }

    // Thread entry point
    public void run() {
        try {
            // Wait until scheduled
            semaphore.acquire();

            // Run the program
            main();
        } catch (InterruptedException e) { }
    }

    // Called by user code to give the OS a chance to switch processes
    public void cooperate() {
        if (stopRequested) {
            stopRequested = false;
            OS.switchProcess();
        }
    }
}
