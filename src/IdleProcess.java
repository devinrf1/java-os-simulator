public class IdleProcess extends UserlandProcess {

    // This process does not print anything
    // It exists so the scheduler always has something runnable
    public void main() {
        while (true) {
            // Cooperate first so we can be switched out promptly
            cooperate();

            // Sleep a bit so this loop is not too busy
            try {
                Thread.sleep(50);
            } catch (Exception e) { }
        }
    }
}
