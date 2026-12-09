package com.pulse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.ScreenshotType;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.options.WaitUntilState;
import com.pulse.common.ApiException;
import com.pulse.dto.UiTestingDtos.UiDebugResponse;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 编辑期内置浏览器：用 Playwright 在后端进程里直接执行 UI 步骤，逐步返回真实截图。
 * 只用于「试运行」，不承载正式执行（正式执行仍走独立 Runner / CI）。
 */
@Service
@RequiredArgsConstructor
public class DebugBrowserService {

    private static final Pattern VAR = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    private final ObjectMapper objectMapper;

    @Value("${pulse.debug-browser.enabled:true}")
    private boolean enabled;

    @Value("${pulse.debug-browser.headless:true}")
    private boolean headless;

    private Playwright playwright;
    private Browser browser;

    public boolean isEnabled() {
        return enabled;
    }

    public UiDebugResponse run(String browserName, String stepsJson, String variablesJson, String baseUrl) {
        if (!enabled) {
            throw ApiException.badRequest("内置调试浏览器未启用");
        }
        List<Map<String, Object>> steps = parseSteps(stepsJson);
        Map<String, String> vars = parseVars(variablesJson);
        List<Map<String, Object>> results = new ArrayList<>();
        String status = "SUCCESS";
        String message = null;
        BrowserContext context = null;
        try {
            context = browser().newContext(new Browser.NewContextOptions()
                    .setViewportSize(1280, 800));
            Page page = context.newPage();
            page.setDefaultTimeout(15000);
            for (int i = 0; i < steps.size(); i++) {
                Map<String, Object> step = steps.get(i);
                long started = System.currentTimeMillis();
                String action = str(step.get("action"), "").toLowerCase();
                String selector = substitute(str(step.get("selector"), ""), vars);
                String value = substitute(str(step.get("value"), ""), vars);
                int timeout = (int) num(step.get("timeout"), 15000);
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("seq", i + 1);
                result.put("action", action);
                result.put("selector", selector);
                result.put("value", value);
                try {
                    perform(page, action, selector, value, timeout, baseUrl);
                    result.put("status", "SUCCESS");
                    result.put("durationMs", System.currentTimeMillis() - started);
                } catch (Exception e) {
                    result.put("status", "FAILED");
                    result.put("durationMs", System.currentTimeMillis() - started);
                    result.put("error", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                    result.put("screenshot", screenshot(page));
                    results.add(result);
                    status = "FAILED";
                    message = "第 " + (i + 1) + " 步失败：" + result.get("error");
                    break;
                }
                result.put("screenshot", screenshot(page));
                results.add(result);
            }
        } catch (PlaywrightException e) {
            throw ApiException.badRequest("内置浏览器执行失败：" + e.getMessage());
        } finally {
            if (context != null) {
                try {
                    context.close();
                } catch (Exception ignored) {
                    // ignore
                }
            }
        }
        if (status.equals("SUCCESS")) {
            message = "内置浏览器执行完成，共 " + steps.size() + " 步";
        }
        return new UiDebugResponse("BROWSER", status, message, results);
    }

    private void perform(Page page, String action, String selector, String value, int timeout, String baseUrl)
            throws Exception {
        switch (action) {
            case "goto" -> {
                String url = selector;
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    String base = baseUrl == null ? "" : baseUrl.replaceAll("/$", "");
                    url = base + (url.startsWith("/") ? "" : "/") + url;
                }
                page.navigate(url, new Page.NavigateOptions()
                        .setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(timeout));
            }
            case "click" -> page.locator(selector).first()
                    .click(new Locator.ClickOptions().setTimeout(timeout));
            case "fill", "input" -> page.locator(selector).first()
                    .fill(value, new Locator.FillOptions().setTimeout(timeout));
            case "select" -> page.locator(selector).first()
                    .selectOption(value, new Locator.SelectOptionOptions().setTimeout(timeout));
            case "asserttext" -> {
                Locator locator = page.locator(selector).first();
                locator.waitFor(new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE).setTimeout(timeout));
                String text = locator.textContent();
                if (value != null && !value.isBlank() && (text == null || !text.contains(value))) {
                    throw new IllegalStateException("文本不匹配，实际为：" + text);
                }
            }
            case "assertvisible" -> page.locator(selector).first()
                    .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(timeout));
            case "wait" -> {
                long ms = value != null && !value.isBlank() ? Long.parseLong(value.trim()) : timeout;
                Thread.sleep(Math.max(0, ms));
            }
            case "js" -> page.evaluate(value);
            case "upload" -> page.setInputFiles(selector, Paths.get(value),
                    new Page.SetInputFilesOptions().setTimeout(timeout));
            default -> throw new IllegalArgumentException("不支持的动作: " + action);
        }
    }

    private String screenshot(Page page) {
        try {
            byte[] bytes = page.screenshot(new Page.ScreenshotOptions()
                    .setType(ScreenshotType.JPEG).setQuality(60));
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return null;
        }
    }

    private synchronized Browser browser() {
        if (playwright == null) {
            playwright = Playwright.create();
        }
        if (browser == null || !browser.isConnected()) {
            browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                    .setHeadless(headless));
        }
        return browser;
    }

    private List<Map<String, Object>> parseSteps(String stepsJson) {
        try {
            List<Map<String, Object>> steps = objectMapper.readValue(stepsJson,
                    new TypeReference<List<Map<String, Object>>>() {
                    });
            if (steps == null || steps.isEmpty()) {
                throw ApiException.badRequest("没有可执行的步骤");
            }
            return steps;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("步骤 JSON 不合法");
        }
    }

    private Map<String, String> parseVars(String variablesJson) {
        if (variablesJson == null || variablesJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> raw = objectMapper.readValue(variablesJson,
                    new TypeReference<Map<String, Object>>() {
                    });
            Map<String, String> vars = new LinkedHashMap<>();
            raw.forEach((k, v) -> vars.put(k, v == null ? "" : String.valueOf(v)));
            return vars;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String substitute(String text, Map<String, String> vars) {
        if (text == null || text.isEmpty() || vars.isEmpty()) {
            return text;
        }
        Matcher m = VAR.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            m.appendReplacement(sb, Matcher.quoteReplacement(vars.getOrDefault(key, m.group(0))));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String str(Object value, String defaultValue) {
        return value == null ? defaultValue : String.valueOf(value);
    }

    private static double num(Object value, double defaultValue) {
        return value instanceof Number n ? n.doubleValue() : defaultValue;
    }
}
