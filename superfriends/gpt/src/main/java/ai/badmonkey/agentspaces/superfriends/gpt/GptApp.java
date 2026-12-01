package ai.badmonkey.agentspaces.superfriends.gpt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;

import java.util.concurrent.CountDownLatch;

/**
 * The Analyst: the gpt peer of the Superfriends fleet. A Spring Boot application on the
 * AgentSpaces starter and agentspaces-springai. It serves {@code gpt-5} to the fleet's model
 * wire, offers the filings, fundamentals, options-chain and chart services, casts the
 * analyst-gpt ballot, serves the hall's vector index as the {@code vectors} asset, and
 * executes paper trades on the ordered orders log. Level 0 (no {@code OPENAI_API_KEY}) runs on
 * a scripted model and a hashing embedder; the fleet sees no difference.
 */
@SpringBootApplication
public class GptApp {

    public static void main(String[] args) throws InterruptedException {
        // A non-web Boot application returns from main once the context is up, and the fleet's threads
        // are daemons, so the JVM would exit at once; block until the context closes (Ctrl-C, SIGTERM).
        ConfigurableApplicationContext context = SpringApplication.run(GptApp.class, args);
        CountDownLatch closed = new CountDownLatch(1);
        context.addApplicationListener((ApplicationListener<ContextClosedEvent>) event -> closed.countDown());
        closed.await();
    }
}
