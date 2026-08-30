package nl.petereijgermans;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.agentic.AgenticServices;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.service.V;

import java.util.Map;

public class BaaVenger {

    public static void main(String[] args) {

        ChatModel model = OllamaChatModel.builder()
                .baseUrl("http://localhost:11434")
                .temperature(0.0)
                .logRequests(true)
                .logResponses(true)
                .modelName("granite4:latest")
                .build();

        var nickWooly = AgenticServices
                .agentBuilder(Wooly.class)
                .chatModel(model)
                .outputKey("object")
                .build();

        System.out.println("Fetching agent card from http://localhost:8080");
        var ironRam = AgenticServices
                .a2aBuilder("http://localhost:8080", IronRam.class)
                .inputKeys("object")
                .outputKey("stones")
                .build();
        System.out.println("Agent card fetched from http://localhost:8080");

        System.out.println("Fetching agent card from http://localhost:8081");
        var bruce = AgenticServices
                .a2aBuilder("http://localhost:8081", Bruce.class)
                .inputKeys("stones")
                .outputKey("result")
                .build();
        System.out.println("Agent card fetched from http://localhost:8081");


        var executeMission = AgenticServices.sequenceBuilder()
                .subAgents(nickWooly, ironRam, bruce)
                .outputKey("result")
                .build();

        System.out.println("Executing mission...");
        Object invoke = executeMission.invoke(Map.of("mission", """
                BaaNos just destroy half the universe using the infinity stones.
                The only way to reverse it is to quickly collect the infinity stones and snap it.
                """));
        System.out.println("-------- Mission results ---------");
        System.out.println(invoke);
    }

    public interface IronRam {

        @Agent
        String collect(@V("object") String keywords);
    }

    public interface Bruce {
        @Agent
        String snap(@V("stones") String stones);
    }
}
