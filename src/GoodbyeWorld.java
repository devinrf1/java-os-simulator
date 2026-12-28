public class GoodbyeWorld extends UserlandProcess {

    // Print a line repeatedly and cooperate with the OS so scheduling can happen
    public void main() {
        while (true) {
            System.out.println("Goodbye world.");

            // Slow the output so it is readable
            try {
                Thread.sleep(50);
            } catch (Exception e) { }

            // Give the OS a chance to switch processes
            cooperate();
        }
    }
}
