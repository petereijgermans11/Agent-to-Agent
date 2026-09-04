package nl.petereijgermans.warroom.a2a;

import dev.langchain4j.agentic.AgenticServices;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import nl.petereijgermans.warroom.config.WarRoomConfig;

/// Builds and caches the LangChain4j A2A client proxies and guards every remote
/// call with the configured timeout.
///
/// Agent card discovery is expensive, so a proxy is created once per
/// endpoint/interface pair instead of once per call.
@ApplicationScoped
public class A2aAgentClients {

    private static final String OUTPUT_KEY = "result";

    private final Map<ClientKey, Object> clients = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Duration timeout;

    public A2aAgentClients(WarRoomConfig config) {
        this.timeout = config.agentTimeout();
    }

    /// Returns the cached proxy for `type` at `endpoint`, creating it on first use.
    public <T> T clientFor(String endpoint, Class<T> type, String inputKey) {
        return type.cast(clients.computeIfAbsent(new ClientKey(endpoint, type),
                key -> AgenticServices.a2aBuilder(key.endpoint(), key.type())
                        .inputKeys(inputKey)
                        .outputKey(OUTPUT_KEY)
                        .build()));
    }

    /// Runs `call` on a virtual thread and aborts it when the timeout elapses.
    ///
    /// @throws AgentCallFailedException when the call fails, times out or is interrupted
    public String callWithTimeout(String agentLabel, Supplier<String> call) {
        CompletableFuture<String> future = CompletableFuture.supplyAsync(call, executor);
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new AgentCallFailedException(agentLabel + " was interrupted", e);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new AgentCallFailedException(
                    "%s did not answer within %ds".formatted(agentLabel, timeout.toSeconds()), e);
        } catch (ExecutionException e) {
            future.cancel(true);
            throw new AgentCallFailedException(agentLabel + " failed: " + rootMessageOf(e), e);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private static String rootMessageOf(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private record ClientKey(String endpoint, Class<?> type) {
    }
}
