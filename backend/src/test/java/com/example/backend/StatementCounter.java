package com.example.backend;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;

@TestConfiguration(proxyBeanMethods = false)
public class StatementCounter implements BeanPostProcessor {

    private static final Set<String> STATEMENTS = Set.of("prepareStatement", "createStatement", "prepareCall");

    private final AtomicInteger statements = new AtomicInteger();

    public <T> Counted<T> count(Supplier<T> action) {
        int before = statements.get();
        T result = action.get();
        return new Counted<>(result, statements.get() - before);
    }

    public record Counted<T>(T result, int statements) {}

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (!(bean instanceof DataSource dataSource)) {
            return bean;
        }
        return Proxy.newProxyInstance(
                DataSource.class.getClassLoader(),
                new Class<?>[] {DataSource.class},
                forwardingTo(dataSource, (target, method, arguments) -> {
                    Object result = method.invoke(target, arguments);
                    return result instanceof Connection connection ? counting(connection) : result;
                }));
    }

    private Connection counting(Connection connection) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[] {Connection.class},
                forwardingTo(connection, (target, method, arguments) -> {
                    if (STATEMENTS.contains(method.getName())) {
                        statements.incrementAndGet();
                    }
                    return method.invoke(target, arguments);
                }));
    }

    private interface Forward {
        Object call(Object target, Method method, Object[] arguments) throws ReflectiveOperationException;
    }

    private static InvocationHandler forwardingTo(Object target, Forward forward) {
        return (proxy, method, arguments) -> {
            try {
                return forward.call(target, method, arguments);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };
    }
}
