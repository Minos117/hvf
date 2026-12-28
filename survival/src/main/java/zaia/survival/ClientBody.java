package zaia.survival;

/** latest values the server sent to this client. Read by name (reflection) from the Pip-Boy, so keep these field names. */
public final class ClientBody {
    public static volatile boolean seen = false;
    public static volatile int depth = 0;
    public static volatile String ill = "";
    public static volatile float temp = 37f, ambient = 22f, thirst = 100f;
    private ClientBody() { }
}
