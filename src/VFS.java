import java.util.HashMap;
import java.util.Map;

public class VFS implements Device {

    // VFS ids map to a device and that device's internal id
    private Device[] devices;
    private int[] deviceIds;

    // Maps names like "random" and "file" to actual device objects
    private Map<String, Device> deviceMap;

    // Build the mapping structures once
    public VFS() {
        devices = new Device[10];
        deviceIds = new int[10];

        for (int i = 0; i < deviceIds.length; i++) {
            deviceIds[i] = -1;
        }

        deviceMap = new HashMap<>();
        deviceMap.put("random", new RandomDevice());
        deviceMap.put("file", new FakeFileSystem());
    }

    // Parse the device name, call the real device, then store the mapping
    public int Open(String s) {
        if (s == null || s.isBlank()) {
            return -1;
        }

        String openString = s.trim();
        int splitIndex = openString.indexOf(' ');

        String deviceName;
        String remainder;

        if (splitIndex == -1) {
            deviceName = openString.toLowerCase();
            remainder = "";
        } else {
            deviceName = openString.substring(0, splitIndex).trim().toLowerCase();
            remainder = openString.substring(splitIndex + 1).trim();
        }

        Device device = deviceMap.get(deviceName);
        if (device == null) {
            return -1;
        }

        int deviceId;
        try {
            deviceId = device.Open(remainder);
        } catch (Exception e) {
            return -1;
        }

        if (deviceId == -1) {
            return -1;
        }

        for (int i = 0; i < devices.length; i++) {
            if (devices[i] == null) {
                devices[i] = device;
                deviceIds[i] = deviceId;
                return i;
            }
        }

        // If VFS is full, undo the device open
        device.Close(deviceId);
        return -1;
    }

    // Close the underlying device entry and free the VFS slot
    public void Close(int id) {
        if (!isValidId(id) || devices[id] == null) {
            return;
        }

        devices[id].Close(deviceIds[id]);
        devices[id] = null;
        deviceIds[id] = -1;
    }

    // Pass through to the real device
    public byte[] Read(int id, int size) {
        if (!isValidId(id) || devices[id] == null) {
            return new byte[0];
        }

        return devices[id].Read(deviceIds[id], size);
    }

    // Pass through to the real device
    public void Seek(int id, int to) {
        if (!isValidId(id) || devices[id] == null) {
            return;
        }

        devices[id].Seek(deviceIds[id], to);
    }

    // Pass through to the real device
    public int Write(int id, byte[] data) {
        if (!isValidId(id) || devices[id] == null) {
            return -1;
        }

        return devices[id].Write(deviceIds[id], data);
    }

    // Check that an id is inside the array
    private boolean isValidId(int id) {
        return id >= 0 && id < devices.length;
    }
}