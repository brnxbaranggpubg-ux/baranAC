package com.baranac.checks;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Bridges successful GrimAC flags into BaranAC's private operator review messages. */
public final class GrimFlagBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("BaranAC/GrimBridge");
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static final AtomicLong CHECK_INSTANCES = new AtomicLong();
    private static final AtomicLong ALERT_HOOKS = new AtomicLong();
    private static final AtomicLong FORWARDED = new AtomicLong();
    private static final AtomicLong SKIPPED = new AtomicLong();
    private static final AtomicLong FAILURES = new AtomicLong();
    private static final AtomicReference<String> LAST_CHECK = new AtomicReference<>("-");
    private static final AtomicReference<String> LAST_PROBLEM = new AtomicReference<>("-");

    private GrimFlagBridge() {}

    /** Called by a constructor Mixin to prove that the nested Grim check class was transformed. */
    public static void recordCheckConstructed() {
        CHECK_INSTANCES.incrementAndGet();
    }

    public static String diagnostics() {
        return "checkInstances=" + CHECK_INSTANCES.get()
                + " alertHooks=" + ALERT_HOOKS.get()
                + " forwarded=" + FORWARDED.get()
                + " skipped=" + SKIPPED.get()
                + " failures=" + FAILURES.get()
                + " lastCheck=" + LAST_CHECK.get()
                + " lastProblem=" + LAST_PROBLEM.get();
    }

    public static void forward(Object grimCheck, Supplier<String> evidenceSupplier) {
        ALERT_HOOKS.incrementAndGet();
        try {
            Object grimPlayer = readField(grimCheck, "player");
            if (grimPlayer == null) {
                skip("Grim Check.player unavailable");
                return;
            }

            Object platformPlayer = readField(grimPlayer, "platformPlayer");
            if (platformPlayer == null) {
                skip("Grim platformPlayer unavailable");
                return;
            }

            Object uuidValue = invoke(platformPlayer, "getUniqueId");
            Object nameValue = invoke(platformPlayer, "getName");
            Object checkValue = invoke(grimCheck, "getCheckName");
            if (!(uuidValue instanceof UUID uuid) || !(nameValue instanceof String name)
                    || !(checkValue instanceof String checkName)) {
                skip("Grim player identity/check name unavailable");
                return;
            }
            LAST_CHECK.set(checkName);

            String evidence = "";
            if (evidenceSupplier != null) {
                try { evidence = evidenceSupplier.get(); }
                catch (RuntimeException ignored) { evidence = "Grim flag (verbose unavailable)"; }
            }

            PlayerViolationService.flagFromGrim(uuid, name, checkName, evidence);
            FORWARDED.incrementAndGet();
            LAST_PROBLEM.set("-");
        } catch (Throwable error) {
            FAILURES.incrementAndGet();
            LAST_PROBLEM.set(error.getClass().getSimpleName() + ": " + safeMessage(error));
            if (WARNED.compareAndSet(false, true)) {
                LOGGER.warn("Could not bridge a GrimAC flag into BaranAC staff alerts. "
                        + "Check that the bundled GrimAC version is compatible.", error);
            }
        }
    }

    private static void skip(String reason) {
        SKIPPED.incrementAndGet();
        LAST_PROBLEM.set(reason);
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return "(no message)";
        return message.length() > 120 ? message.substring(0, 117) + "..." : message;
    }

    private static Object readField(Object instance, String fieldName) throws ReflectiveOperationException {
        if (instance == null) return null;
        Class<?> type = instance.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                if (!field.trySetAccessible()) throw new IllegalAccessException(fieldName);
                return field.get(instance);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName);
    }

    private static Object invoke(Object instance, String methodName) throws ReflectiveOperationException {
        Method method = instance.getClass().getMethod(methodName);
        if (!method.trySetAccessible()) throw new IllegalAccessException(methodName);
        return method.invoke(instance);
    }
}
