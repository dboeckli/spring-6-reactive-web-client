package guru.springframework.spring6reactivewebclient.test.config;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.Ports;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.util.TestSocketUtils;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.ContainerState;

import java.io.File;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ComposeTestSupport {

    public static final String MONGODB_SERVICE = "mongodb";

    public static final int MONGODB_PORT = 27017;

    public static final String AUTH_SERVER_SERVICE = "auth-server";

    public static final int AUTH_SERVER_PORT = 9000;

    public static final String REACTIVE_MONGO_SERVICE = "reactive-mongo";

    public static final int REACTIVE_MONGO_PORT = 8083;

    public static final String GATEWAY_SERVICE = "gateway";

    public static final int GATEWAY_PORT = 8080;

    public static final String BUSYBOX_SERVICE = "busybox";

    private static final String PROJECT_NAME = "spring-6-reactive-web-client";

    private static final String MONGODB_HOST_PORT_ENV = "MONGODB_HOST_PORT";

    private static final String AUTH_SERVER_HOST_PORT_ENV = "AUTH_SERVER_HOST_PORT";

    private static final String REACTIVE_MONGO_HOST_PORT_ENV = "REACTIVE_MONGO_HOST_PORT";

    private static final String GATEWAY_HOST_PORT_ENV = "GATEWAY_HOST_PORT";

    private ComposeTestSupport() {
    }

    public static ComposeContainer composeContainer(Class<?> testClass, String... services) {
        ComposeContainer composeContainer = new ComposeContainer(projectName(testClass), new File("compose.yaml"));
        if (services.length > 0) {
            composeContainer.withServices(services);
        }
        reserveHostPorts().forEach((name, port) -> composeContainer.withEnv(name, String.valueOf(port)));
        return composeContainer;
    }

    public static String projectName(Class<?> testClass) {
        String className = testClass.getSimpleName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        return PROJECT_NAME + "-" + className;
    }

    public static String serviceUrl(ComposeContainer composeContainer, String serviceName, int servicePort) {
        return "http://" + DockerClientFactory.instance().dockerHostIpAddress() + ":"
                + mappedComposePort(composeContainer, serviceName, servicePort);
    }

    public static void registerAuthServerProperties(DynamicPropertyRegistry registry,
            ComposeContainer composeContainer) {
        registry.add("security.auth-server-health-url",
                () -> serviceUrl(composeContainer, AUTH_SERVER_SERVICE, AUTH_SERVER_PORT));
        registry.add("spring.security.oauth2.client.provider.springauth.token-uri",
                () -> serviceUrl(composeContainer, AUTH_SERVER_SERVICE, AUTH_SERVER_PORT) + "/oauth2/token");
    }

    public static void registerReactiveMongoUrl(DynamicPropertyRegistry registry, ComposeContainer composeContainer) {
        registry.add("webclient.reactive-mongo-url",
                () -> serviceUrl(composeContainer, REACTIVE_MONGO_SERVICE, REACTIVE_MONGO_PORT));
    }

    public static void registerGatewayUrl(DynamicPropertyRegistry registry, ComposeContainer composeContainer) {
        registry.add("webclient.reactive-mongo-url", () -> serviceUrl(composeContainer, GATEWAY_SERVICE, GATEWAY_PORT));
    }

    public static void registerApplicationProperties(DynamicPropertyRegistry registry,
            ComposeContainer composeContainer) {
        registerAuthServerProperties(registry, composeContainer);
        registerGatewayUrl(registry, composeContainer);
    }

    private static Map<String, Integer> reserveHostPorts() {
        Set<Integer> reservedPorts = new HashSet<>();
        Map<String, Integer> hostPorts = new LinkedHashMap<>();
        for (String envName : new String[] { MONGODB_HOST_PORT_ENV, AUTH_SERVER_HOST_PORT_ENV,
                REACTIVE_MONGO_HOST_PORT_ENV, GATEWAY_HOST_PORT_ENV }) {
            hostPorts.put(envName, findAvailableTcpPort(reservedPorts));
        }
        return hostPorts;
    }

    private static int findAvailableTcpPort(Set<Integer> reservedPorts) {
        int port;
        do {
            port = TestSocketUtils.findAvailableTcpPort();
        }
        while (!reservedPorts.add(port));
        return port;
    }

    private static int mappedComposePort(ComposeContainer composeContainer, String serviceName, int containerPort) {
        ContainerState container = composeContainer.getContainerByServiceName(serviceName)
            .orElseThrow(() -> new IllegalStateException("Compose service not found: " + serviceName));
        Ports.Binding[] bindings = container.getContainerInfo()
            .getNetworkSettings()
            .getPorts()
            .getBindings()
            .get(new ExposedPort(containerPort));
        if (bindings == null || bindings.length == 0 || bindings[0] == null) {
            throw new IllegalStateException(
                    "No host port binding found for service " + serviceName + " port " + containerPort);
        }
        return Integer.parseInt(bindings[0].getHostPortSpec());
    }

}
