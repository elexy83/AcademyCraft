package cn.lambdalib2.event;

/**
 * Port of Forge's Event base class (cancelation + result).
 */
public class Event {

    public enum Result {
        DENY, DEFAULT, ALLOW
    }

    private boolean isCanceled = false;
    private Result result = Result.DEFAULT;

    public Event() {
    }

    public boolean isCancelable() {
        return getClass().isAnnotationPresent(Cancelable.class);
    }

    public boolean isCanceled() {
        return isCanceled;
    }

    public void setCanceled(boolean cancel) {
        if (!isCancelable()) {
            throw new UnsupportedOperationException(
                    "Attempted to call Event#setCanceled() on a non-cancelable event of type: " + this.getClass().getCanonicalName());
        }
        isCanceled = cancel;
    }

    public Result getResult() {
        return result;
    }

    public void setResult(Result value) {
        result = value;
    }
}
