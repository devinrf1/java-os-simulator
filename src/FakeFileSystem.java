import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Arrays;

public class FakeFileSystem implements Device {

    // Small fixed-size table of open files
    private RandomAccessFile[] files;

    // Create the device table
    public FakeFileSystem() {
        files = new RandomAccessFile[10];
    }

    // Open a file and return its table index
    public int Open(String s) {
        if (s == null || s.isBlank()) {
            throw new IllegalArgumentException("Filename cannot be empty.");
        }

        for (int i = 0; i < files.length; i++) {
            if (files[i] == null) {
                try {
                    files[i] = new RandomAccessFile(s.trim(), "rw");
                    return i;
                } catch (IOException e) {
                    return -1;
                }
            }
        }

        return -1;
    }

    // Close the file and clear the entry
    public void Close(int id) {
        if (!isValidId(id) || files[id] == null) {
            return;
        }

        try {
            files[id].close();
        } catch (IOException e) { }
        finally {
            files[id] = null;
        }
    }

    // Read up to size bytes from the file
    public byte[] Read(int id, int size) {
        if (!isValidId(id) || files[id] == null || size < 0) {
            return new byte[0];
        }

        try {
            byte[] data = new byte[size];
            int bytesRead = files[id].read(data);

            if (bytesRead == -1) {
                return new byte[0];
            }

            if (bytesRead < size) {
                return Arrays.copyOf(data, bytesRead);
            }

            return data;
        } catch (IOException e) {
            return new byte[0];
        }
    }

    // Move the file pointer
    public void Seek(int id, int to) {
        if (!isValidId(id) || files[id] == null || to < 0) {
            return;
        }

        try {
            files[id].seek(to);
        } catch (IOException e) { }
    }

    // Write the bytes and return how many were written
    public int Write(int id, byte[] data) {
        if (!isValidId(id) || files[id] == null || data == null) {
            return -1;
        }

        try {
            files[id].write(data);
            return data.length;
        } catch (IOException e) {
            return -1;
        }
    }

    // Check that an id is inside the array
    private boolean isValidId(int id) {
        return id >= 0 && id < files.length;
    }
}