public interface Device {

    // Open a device instance and return that device's internal id
    int Open(String s);

    // Close the device instance referenced by id
    void Close(int id);

    // Read size bytes from the device instance referenced by id
    byte[] Read(int id, int size);

    // Move forward inside the device instance referenced by id
    void Seek(int id, int to);

    // Write data to the device instance referenced by id
    int Write(int id, byte[] data);
}