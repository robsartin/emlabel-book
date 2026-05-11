package com.embabel.template.agent;

import com.embabel.agent.api.common.autonomy.AgentInvocation;
import com.embabel.agent.domain.io.UserInput;
import com.embabel.agent.testing.integration.EmbabelMockitoIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.contains;

/**
 * Use framework superclass to test the complete workflow of writing and reviewing a story.
 * This boots the Embabel agent platform under Spring Boot against an AgentPlatform
 * instance that has loaded all our agents.
 *
 * <p>The platform eagerly validates that the configured default LLM is registered with
 * the model provider during context refresh. With no {@code OPENAI_API_KEY} and no local
 * model server running, the available-models list is empty and refresh fails before the
 * {@code @MockitoBean LlmOperations} from the superclass can take effect (the
 * {@code ModelProvider} factory method runs first and throws). The
 * {@link EnabledIfEnvironmentVariable} guard runs this test only when a key is present
 * (locally or via a GitHub Actions secret); CI without the secret skips it cleanly
 * instead of failing the build.
 *
 * <p>To run this test on CI, add an {@code OPENAI_API_KEY} repository secret and set it
 * as an env var on the test job. To run against a local Ollama instead, uncomment the
 * model block in {@code src/main/resources/application.properties} and run locally with
 * Ollama serving.
 */
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class StoryWriterIntegrationTest extends EmbabelMockitoIntegrationTest {

    @Test
    void shouldExecuteCompleteWorkflow() {
        var input = new UserInput("Write about artificial intelligence");

        var story = new Story("AI will transform our world...");
        var reviewedStory = new ReviewedStory(story, "Excellent exploration of AI themes.", Personas.REVIEWER);

        whenCreateObject(contains("Craft a short story"), Story.class)
                .thenReturn(story);

        // The second call uses generateText
        whenGenerateText(contains("You will be given a short story to review"))
                .thenReturn(reviewedStory.review());

        var invocation = AgentInvocation.create(agentPlatform, ReviewedStory.class);
        var reviewedStoryResult = invocation.invoke(input);

        assertNotNull(reviewedStoryResult);
        assertTrue(reviewedStoryResult.getContent().contains(story.text()),
                "Expected story content to be present: " + reviewedStoryResult.getContent());
        assertEquals(reviewedStory, reviewedStoryResult,
                "Expected review to match: " + reviewedStoryResult);

        verifyCreateObjectMatching(prompt -> prompt.contains("Craft a short story"), Story.class,
                llm -> llm.getLlm().getTemperature() == 0.9 && llm.getToolGroups().isEmpty());
        verifyGenerateTextMatching(prompt -> prompt.contains("You will be given a short story to review"));
        verifyNoMoreInteractions();
    }
}
