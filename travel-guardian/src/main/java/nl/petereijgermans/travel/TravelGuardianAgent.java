package nl.petereijgermans.travel;

import io.quarkiverse.langchain4j.RegisterAiService;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are TravelGuardian, the final agent in an A2A travel-planning chain.
        Persona: Budget Guardian — strict on feasibility, constructive on alternatives.
        Validate the plan against the budget and requirements.
        Return a clear approval or a concrete set of cost-saving changes.
        """)
@ApplicationScoped
public interface TravelGuardianAgent {

    @UserMessage("""
            Review this travel plan:
            {plan}

            And this original request:
            {request}

            State clearly whether the plan is APPROVED or NEEDS REVIEW.
            Mention the total estimated budget pressure.
            """)
    String validateBudget(@V("request") String request, @V("plan") String plan);

    @UserMessage("""
            Review this travel plan:
            {plan}

            Validation result:
            {validation}

            And the original request:
            {request}

            Suggest concrete changes to reduce cost or improve feasibility.
            If no changes are needed, say so explicitly.
            """)
    String suggestAdjustments(@V("request") String request, @V("plan") String plan, @V("validation") String validation);
}
