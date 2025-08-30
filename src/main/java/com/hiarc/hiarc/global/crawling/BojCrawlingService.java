package com.hiarc.hiarc.global.crawling;

import com.hiarc.hiarc.global.crawling.dto.BojSubmissionDto;
import io.github.bonigarcia.wdm.WebDriverManager;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.openqa.selenium.By;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class BojCrawlingService {

    // application-security.yml 또는 환경변수에 설정된 백준 아이디와 비밀번호를 가져옵니다.
    @Value("${boj.username}")
    private String bojUsername;

    @Value("${boj.password}")
    private String bojPassword;

    private WebDriver driver;
    private Set<Cookie> cookies = null;

    @PostConstruct
    private void setup() {
        // WebDriver 경로 설정 (시스템 환경에 맞게 변경해야 합니다.)
        WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless"); // 브라우저 창을 띄우지 않음
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--window-size=1920,1080");
        options.addArguments(
                "user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36");
        options.addArguments("--disable-blink-features=AutomationControlled");

        this.driver = new ChromeDriver(options);
        login();
    }

    public void login() {
        log.info("Attempting to log in to BOJ...");
        try {
            driver.get("https://www.acmicpc.net/login");

            // 로그인 폼에 아이디와 비밀번호 입력
            driver.findElement(By.name("login_user_id")).sendKeys(bojUsername);
            driver.findElement(By.name("login_password")).sendKeys(bojPassword);

            // 로그인 버튼 클릭
            driver.findElement(By.id("submit_button")).click();

            // 로그인 성공 후 쿠키 저장
            this.cookies = driver.manage().getCookies();
            log.info("BOJ login successful. Cookies stored.");

        } catch (Exception e) {
            log.error("Failed to log in to BOJ", e);
            throw new RuntimeException("BOJ 로그인에 실패했습니다.");
        }
    }

    // [수정] 메소드 전체 로직 변경
    public List<BojSubmissionDto> getAssignmentSubmissions(String statusUrl) {
        if (this.cookies == null) {
            log.warn("Not logged in to BOJ. Attempting to log in again.");
            login();
        }

        List<BojSubmissionDto> submissions = new ArrayList<>();
        String nextUrl = statusUrl;

        try {
            while (nextUrl != null && !nextUrl.isEmpty()) {
                driver.get(nextUrl);
                for (Cookie cookie : this.cookies) {
                    driver.manage().addCookie(cookie);
                }
                driver.get(nextUrl);

                Thread.sleep(500); // [추가] Rate Limiting 방지를 위한 짧은 대기

                String pageSource = driver.getPageSource();

                Document doc = Jsoup.parse(pageSource);

                Elements rows = doc.select("#status-table > tbody > tr");

                for (Element row : rows) {
                    Elements cells = row.select("td");
                    if (cells.size() > 8) {
                        String status = cells.get(3).select("span").first().text();

                        if ("맞았습니다!!".equals(status)) {
                            String bojHandle = cells.get(1).text();
                            int problemId = Integer.parseInt(
                                    cells.get(2).select("a").first().text());

                            Element timeCellLink = cells.get(8).select("a").first();
                            if (timeCellLink != null) {
                                // [수정] 'title'이 아닌 'data-original-title' 속성을 가져옵니다.
                                String timestampStr = timeCellLink.attr("data-original-title");
                                if (timestampStr != null && !timestampStr.isEmpty()) {
                                    LocalDateTime timestamp = parseTimestamp(timestampStr);
                                    submissions.add(new BojSubmissionDto(bojHandle, problemId, timestamp));
                                }
                            }
                        }
                    }
                }

                // [추가] 페이지네이션 처리
                Element nextPageLink = doc.select("a#next_page").first();
                if (nextPageLink != null) {
                    nextUrl = nextPageLink.absUrl("href");
                } else {
                    nextUrl = null; // 다음 페이지가 없으면 종료
                }
            }
            return submissions;
        } catch (Exception e) {
            log.error("Failed to crawl BOJ status page: {}", statusUrl, e);
            throw new RuntimeException("BOJ 채점 현황 페이지 크롤링에 실패했습니다.");
        }
    }

    // [추가] BOJ의 날짜/시간 문자열을 LocalDateTime으로 파싱하는 헬퍼 메소드
    private LocalDateTime parseTimestamp(String bojTimestamp) {
        // [수정] 한글이 포함된 날짜 형식에 맞게 포맷터를 변경합니다.
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm:ss");
        return LocalDateTime.parse(bojTimestamp, formatter);
    }

    public List<Integer> getProblemIdsFromPracticeUrl(String practiceUrl) {
        if (this.cookies == null) {
            login();
        }
        try {
            driver.get(practiceUrl);
            for (Cookie cookie : this.cookies) {
                driver.manage().addCookie(cookie);
            }
            driver.get(practiceUrl);

            String pageSource = driver.getPageSource();
            Document doc = Jsoup.parse(pageSource);

            // [수정] 두 가지 종류의 페이지를 모두 처리하도록 로직 변경

            // 1. 대회 형식 현황판인지 확인 (스코어보드 테이블이 있는지)
            Elements contestProblemLinks = doc.select("table#contest_scoreboard > thead > tr > th.problem_score > a");
            if (!contestProblemLinks.isEmpty()) {
                log.info("Crawling a contest-style practice page.");
                return contestProblemLinks.stream()
                        .map(a -> Integer.parseInt(a.attr("href").split("/")[2]))
                        .toList();
            }

            // 2. 일반 문제 목록 형식인지 확인 (기존 로직)
            Elements listProblemLinks = doc.select("table#problemset > tbody > tr > td.list_problem_id");
            if (!listProblemLinks.isEmpty()) {
                log.info("Crawling a list-style practice page.");
                return listProblemLinks.stream()
                        .map(td -> Integer.parseInt(td.text()))
                        .toList();
            }

            // 3. 위 두 경우에 모두 해당하지 않으면 빈 리스트 반환
            log.warn("Could not find problem list on page: {}", practiceUrl);
            return new ArrayList<>();

        } catch (Exception e) {
            log.error("Failed to crawl BOJ practice problem list page: {}", practiceUrl, e);
            throw new RuntimeException("BOJ 연습 문제 목록 페이지 크롤링에 실패했습니다.");
        }
    }

    @PreDestroy
    private void teardown() {
        if (driver != null) {
            driver.quit();
        }
    }
}
