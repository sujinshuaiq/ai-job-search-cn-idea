package cn.jobsearch.service.browser;

import cn.jobsearch.config.AiProperties;
import cn.jobsearch.dto.BrowserIntentRequest;
import cn.jobsearch.dto.BrowserIntentResponse;
import cn.jobsearch.service.ApiException;
import cn.jobsearch.service.agent.StructuredAiService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BossSearchIntentServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final StructuredAiService deepSeekClient = mock(StructuredAiService.class);

    @Test
    void parsesChineseIntentWithoutAiKey() {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("帮我搜集杭州 Java 后端岗位数据，最多 8 个"));

        assertThat(result.query()).isEqualTo("Java 后端");
        assertThat(result.city()).isEqualTo("杭州");
        assertThat(result.maxItems()).isEqualTo(8);
        assertThat(result.mode()).isEqualTo("LOCAL_RULES");
        assertThat(result.requiresManualSearch()).isTrue();
    }

    @Test
    void removesStandaloneChineseSearchVerb() {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("帮我在杭州找 10 个 Java 后端岗位"));

        assertThat(result.query()).isEqualTo("Java 后端");
        assertThat(result.city()).isEqualTo("杭州");
        assertThat(result.maxItems()).isEqualTo(10);
    }

    @Test
    void rejectsMissingKeywordAfterRemovingLargeCount() {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        assertThatThrownBy(() -> service.parse(new BrowserIntentRequest("杭州找100个岗位")))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo("INTENT_QUERY_REQUIRED"));
    }

    @ParameterizedTest
    @CsvSource({
            "100个, 20",
            "999999999999999999999条, 20",
            "００８　份, 8",
            "0000个, 1",
            "20个, 20"
    })
    void removesWholeCountWithoutChangingNumericKeywords(String count, int expectedMax) {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("杭州 Java 17 后端岗位，最多" + count));

        assertThat(result.query()).isEqualTo("Java 17 后端");
        assertThat(result.maxItems()).isEqualTo(expectedMax);
    }

    @Test
    void parsesEnglishCityKeywordAndLeadingCount() {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("Find 5 Java backend jobs in Shanghai"));

        assertThat(result.query()).isEqualTo("Java backend");
        assertThat(result.city()).isEqualTo("上海");
        assertThat(result.maxItems()).isEqualTo(5);
        assertThat(result.mode()).isEqualTo("LOCAL_RULES");
    }

    @Test
    void leadingCountTakesPriorityOverVersionBeforeJobs() {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("Find 5 Java 17 jobs in Shanghai"));

        assertThat(result.query()).isEqualTo("Java 17");
        assertThat(result.city()).isEqualTo("上海");
        assertThat(result.maxItems()).isEqualTo(5);
    }

    @ParameterizedTest
    @CsvSource({
            "Find 100 Java backend jobs, 20",
            "Top　００８　Java backend positions, 8",
            "Find 8 个 Java backend 岗位, 8",
            "Get 999999999999999999999 Java backend jobs, 20",
            "Search 000 Java backend jobs, 1"
    })
    void parsesEntireEnglishLeadingCount(String text, int expectedMax) {
        BossSearchIntentService service = new BossSearchIntentService(new AiProperties(), deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest(text));

        assertThat(result.query()).isEqualTo("Java backend");
        assertThat(result.maxItems()).isEqualTo(expectedMax);
    }

    @Test
    void usesDeepSeekJsonIntentWhenConfigured() {
        AiProperties properties = new AiProperties();
        properties.setApiKey("test-key");
        when(deepSeekClient.completeJson(anyString(), anyString(), eq(BossSearchIntentService.AiIntent.class)))
                .thenReturn(new BossSearchIntentService.AiIntent("Spring Boot 开发", "深圳", 12));
        BossSearchIntentService service = new BossSearchIntentService(properties, deepSeekClient, objectMapper);

        BrowserIntentResponse result = service.parse(new BrowserIntentRequest("任意自然语言"));

        assertThat(result.query()).isEqualTo("Spring Boot 开发");
        assertThat(result.city()).isEqualTo("深圳");
        assertThat(result.maxItems()).isEqualTo(12);
        assertThat(result.mode()).isEqualTo("DEEPSEEK");
        assertThat(result.requiresManualSearch()).isTrue();
    }
}
