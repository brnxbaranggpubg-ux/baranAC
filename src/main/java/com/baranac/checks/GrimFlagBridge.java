package com.baranac.checks;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** Bridges successful GrimAC flags into BaranAC's private operator review messages. */
public final class GrimFlagBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("BaranAC/GrimBridge");
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private GrimFlagBridge() {}

    public static void forward(Object grimCheck, Supplier<String> evidenceSupplier) {
        try {
            Object grimPlayer = readField(grimCheck, "player");
            if (grimPlayer == null) return;

            Object platformPlayer = readField(grimPlayer, "platformPlayer");
            if (platformPlayer == null) return;

            Object uuidValue = invoke(platformPlayer, "getUniqueId");
            Object nameValue = invoke(platformPlayer, "getName");
            Object checkValue = invoke(grimCheck, "getCheckName");
            if (!(uuidValue instanceof UUID uuid) || !(nameValue instanceof String name)
                    || !(checkValue instanceof String checkName)) return;

            String evidence = "";
            if (evidenceSupplier != null) {
                try { evidence = evidenceSupplier.get(); }
                catch (RuntimeException ignored) { evidence = "Grim flag (verbose unavailable)"; }
            }

            PlayerViolationService.flagFromGrim(uuid, name, checkName, evidence);
        } catch (Throwable error) {
            if (WARNED.compareAndSet(false, true)) {
                LOGGER.warn("Could not bridge a GrimAC flag into BaranAC staff alerts. "
                        + "Check that the bundled GrimAC version is compatible.", error);
            }
        }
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
