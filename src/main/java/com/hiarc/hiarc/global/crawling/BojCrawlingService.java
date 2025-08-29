package com.hiarc.hiarc.global.crawling;

import com.hiarc.hiarc.global.crawling.dto.BojPracticeStatusDto;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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
        System.setProperty("webdriver.chrome.driver", "chromedriver.exe");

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

    public List<BojPracticeStatusDto> getAssignmentStatus(String practiceUrl) {
        if (this.cookies == null) {
            log.warn("Not logged in to BOJ. Attempting to log in again.");
            login();
        }

        try {
            // 저장된 쿠키를 현재 드라이버 세션에 추가
            // 매번 페이지를 새로 열기 전에 쿠키를 설정해야 할 수 있습니다.
            driver.get(practiceUrl);
            for (Cookie cookie : this.cookies) {
                driver.manage().addCookie(cookie);
            }
            // 쿠키 설정 후 다시 페이지 로드
            driver.get(practiceUrl);

            // 페이지 소스 가져오기
            String pageSource = driver.getPageSource();
            Document doc = Jsoup.parse(pageSource);

            // 1. 테이블 헤더에서 문제 번호 목록 추출
            Elements problemLinks = doc.select("table > thead > tr > th > a");
            List<Integer> problems = problemLinks.stream()
                    .map(a -> Integer.parseInt(a.attr("href").split("/")[2]))
                    .collect(Collectors.toList());

            // 2. 테이블 바디에서 학생별 풀이 정보 추출
            Elements rows = doc.select("table > tbody > tr");
            List<BojPracticeStatusDto> statuses = new ArrayList<>();

            for (Element row : rows) {
                // 2-1. bojHandle 추출
                String bojHandle = row.select("th").get(1).text();

                // 2-2. 해당 학생이 푼 문제 목록 추출 (class="accepted" 인 경우)
                Elements resultCells = row.select("td");
                List<Integer> solvedProblems = new ArrayList<>();
                for (int i = 0; i < resultCells.size() - 1; i++) { // 마지막 '맞은 문제 수' 제외
                    Element cell = resultCells.get(i);
                    if (cell.hasClass("accepted")) {
                        solvedProblems.add(problems.get(i));
                    }
                }
                statuses.add(new BojPracticeStatusDto(bojHandle, solvedProblems));
            }

            return statuses;

        } catch (Exception e) {
            log.error("Failed to crawl BOJ practice page: {}", practiceUrl, e);
            // 로그인 세션이 만료되었을 수 있으므로 재로그인 시도
            login();
            // 재시도 로직을 추가하거나 예외를 던질 수 있습니다.
            throw new RuntimeException("BOJ 과제 페이지 크롤링에 실패했습니다.");
        }
    }

    @PreDestroy
    private void teardown() {
        if (driver != null) {
            driver.quit();
        }
    }
}
