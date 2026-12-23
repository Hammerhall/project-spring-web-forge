package io.hammerhall.springweb.support;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.actuate.endpoint.Access;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.annotation.WebEndpoint;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.type.AnnotationMetadata;

/**
 * Опасные адреса Actuator — подставные: те же имена и те же умолчания доступа, что у Boot, но вместо дампа памяти и потоков —
 * строка, вместо остановки — ничего. Настоящий дамп вынес бы наружу всю память проверки. Открыл решение {@code /heapdump} или нет,
 * видно и так.
 */
final class StandInEndpoints implements ImportBeanDefinitionRegistrar {

    @Override
    public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
        BootTask.Plan plan = ((ConfigurableListableBeanFactory) registry).getBean(BootTask.PLAN, BootTask.Plan.class);
        if (plan.actuator()) {
            registry.registerBeanDefinition("heapDumpWebEndpoint", new RootBeanDefinition(HeapDump.class));
            registry.registerBeanDefinition("dumpEndpoint", new RootBeanDefinition(ThreadDump.class));
            registry.registerBeanDefinition("loggersEndpoint", new RootBeanDefinition(Loggers.class));
            registry.registerBeanDefinition("shutdownEndpoint", new RootBeanDefinition(Shutdown.class));
        }
    }

    @WebEndpoint(id = "heapdump", defaultAccess = Access.NONE)
    static final class HeapDump {
        @ReadOperation public String heapDump() { return "дамп памяти приложения"; }
    }

    @Endpoint(id = "threaddump")
    static final class ThreadDump {
        @ReadOperation public String threadDump() { return "дамп потоков приложения"; }
    }

    @Endpoint(id = "loggers")
    static final class Loggers {
        @ReadOperation public String loggers() { return "уровни журнала приложения"; }
    }

    @Endpoint(id = "shutdown", defaultAccess = Access.NONE)
    static final class Shutdown {
        @WriteOperation public String shutdown() { return "приложение остановлено"; }
    }
}
