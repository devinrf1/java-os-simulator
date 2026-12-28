public class KernelMessage {

    // Process sending the message
    private int senderPid;

    // Process receiving the message
    private int targetPid;

    // Message type
    private int what;

    // Message data
    private byte[] data;

    // Create a new message
    public KernelMessage(int targetPid, int what, byte[] data) {
        this.senderPid = -1;
        this.targetPid = targetPid;
        this.what = what;

        if (data == null) {
            this.data = new byte[0];
        } else {
            this.data = new byte[data.length];
            for (int i = 0; i < data.length; i++) {
                this.data[i] = data[i];
            }
        }
    }

    // Copy a message so processes do not share the same object
    public KernelMessage(KernelMessage other) {
        this.senderPid = other.senderPid;
        this.targetPid = other.targetPid;
        this.what = other.what;

        if (other.data == null) {
            this.data = new byte[0];
        } else {
            this.data = new byte[other.data.length];
            for (int i = 0; i < other.data.length; i++) {
                this.data[i] = other.data[i];
            }
        }
    }

    public int getSenderPid() {
        return senderPid;
    }

    public void setSenderPid(int senderPid) {
        this.senderPid = senderPid;
    }

    public int getTargetPid() {
        return targetPid;
    }

    public void setTargetPid(int targetPid) {
        this.targetPid = targetPid;
    }

    public int getWhat() {
        return what;
    }

    public void setWhat(int what) {
        this.what = what;
    }

    public byte[] getData() {
        return data;
    }

    public void setData(byte[] data) {
        if (data == null) {
            this.data = new byte[0];
        } else {
            this.data = new byte[data.length];
            for (int i = 0; i < data.length; i++) {
                this.data[i] = data[i];
            }
        }
    }

    public String toString() {
        return "from: " + senderPid + " to: " + targetPid + " what: " + what;
    }
}