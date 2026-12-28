import java.util.Random;

public class RandomDevice implements Device {

    // Small fixed-size table of random devices
    private Random[] randoms;

    // Create the device table
    public RandomDevice() {
        randoms = new Random[10];
    }

    // Open a Random object and return its table index
    public int Open(String s) {
        for (int i = 0; i < randoms.length; i++) {
            if (randoms[i] == null) {
                if (s != null && !s.isBlank()) {
                    try {
                        randoms[i] = new Random(Integer.parseInt(s.trim()));
                    } catch (Exception e) {
                        return -1;
                    }
                } else {
                    randoms[i] = new Random();
                }

                return i;
            }
        }

        return -1;
    }

    // Close by clearing the entry
    public void Close(int id) {
        if (!isValidId(id)) {
            return;
        }

        randoms[id] = null;
    }

    // Fill and return an array of random bytes
    public byte[] Read(int id, int size) {
        if (!isValidId(id) || randoms[id] == null || size < 0) {
            return new byte[0];
        }

        byte[] data = new byte[size];
        randoms[id].nextBytes(data);
        return data;
    }

    // Seek just consumes bytes and throws them away
    public void Seek(int id, int to) {
        if (to <= 0) {
            return;
        }

        Read(id, to);
    }

    // Random does not support write
    public int Write(int id, byte[] data) {
        return 0;
    }

    // Check that an id is inside the array
    private boolean isValidId(int id) {
        return id >= 0 && id < randoms.length;
    }
}