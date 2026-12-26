package cn.jobsearch.service;

import cn.jobsearch.domain.JobPosting;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JobKeyGeneratorTest {
    private final JobKeyGenerator generator = new JobKeyGenerator();

    @Test
    void normalizesUrlBeforeHashing() {
        JobPosting first = job("https://WWW.zhipin.com/job_detail/abc.html/?ka=one", "公司", "职位", "杭州");
        JobPosting second = job("https://www.zhipin.com/job_detail/abc.html?ka=two", "公司", "职位", "杭州");
        assertThat(generator.keyFor(first)).isEqualTo(generator.keyFor(second));
        assertThat(generator.keyFor(first)).hasSize(64);
    }

    @Test
    void keepsOfficialJobIdsButDiscardsTrackingParameters() {
        String tencent = "https://careers.tencent.com/zh-cn/jobdesc.html";
        assertThat(generator.normalizeUrl(tencent + "?from=share&postId=123&track=abc#details"))
                .isEqualTo(tencent + "?postId=123");
        assertThat(generator.keyFor(job(tencent + "?postId=123", "公司", "后端", "杭州")))
                .isNotEqualTo(generator.keyFor(job(tencent + "?postId=456", "公司", "后端", "杭州")));
        String alibaba = "https://talent.alibaba.com/off-campus/position-detail";
        assertThat(generator.normalizeUrl(alibaba + "?positionId=777&track_id=xyz"))
                .isEqualTo(alibaba + "?positionId=777");
    }

    @Test
    void doesNotKeepUnrecognizedOrNonNumericQueryValues() {
        String other = "https://careers.tencent.com.example.org/jobdesc.html";
        assertThat(generator.normalizeUrl(other + "?postId=123")).isEqualTo(other);
        String official = "https://careers.tencent.com/jobdesc.html";
        assertThat(generator.normalizeUrl(official + "?postId=abc&track=123")).isEqualTo(official);
    }

    @Test
    void compositeFallbackIsStableAndCityAware() {
        JobPosting first = job("", " 示例公司 ", "Java 工程师", "杭州");
        JobPosting second = job("", "示例公司", "Java 工程师", "杭州");
        JobPosting otherCity = job("", "示例公司", "Java 工程师", "上海");
        assertThat(generator.keyFor(first)).isEqualTo(generator.keyFor(second));
        assertThat(generator.keyFor(first)).isNotEqualTo(generator.keyFor(otherCity));
    }

    private JobPosting job(String url, String company, String title, String city) {
        JobPosting job = new JobPosting();
        job.setSourceUrl(url); job.setCompany(company); job.setTitle(title); job.setCity(city);
        return job;
    }
}
