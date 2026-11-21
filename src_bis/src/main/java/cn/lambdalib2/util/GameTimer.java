package cn.lambdalib2.util;

import net.minecraft.util.Util;

/**
 * Port of LambdaLib2 GameTimer. Time in seconds, measured separately on each logical side.
 * The client timer stops while the game is paused (same as the original).
 */
public enum GameTimer {
    INSTANCE;

    GameTimer() {}

    static long storedTime, timeLag;

    static long beginTimeClient, beginTimeServer;

    public static double getTime() {
        boolean isClient = SideUtils.getRuntimeSide() == Side.CLIENT;
        return getTime(isClient);
    }

    public static double getAbsTime() {
        return getTime(false);
    }

    private static double getTime(boolean isClient) {
        if (isClient) {
            if (beginTimeClient == 0) beginTimeClient = getRawTimeClient();
            long elapsed = getRawTimeClient() - beginTimeClient;
            return elapsed / 1000.0;
        } else {
            if (beginTimeServer == 0) beginTimeServer = getRawTimeServer();
            long elapsed = getRawTimeServer() - beginTimeServer;
            return elapsed / 1000.0;
        }
    }

    static long getRawTimeClient() {
        long time = Util.getMeasuringTimeMs();
        if (GameTimerClient.isGamePaused()) {
            timeLag = time - storedTime;
        } else {
            storedTime = time - timeLag;
        }
        return time - timeLag;
    }

    private static long getRawTimeServer() {
        return Util.getMeasuringTimeMs();
    }

    /**
     * In case GameTimer isn't queried frequently, use this to prevent huge (and incorrect) time lag.
     * Called every client tick by LambdaLib2's client initializer.
     */
    public static void onClientTick() {
        getRawTimeClient();
    }

}
