package org.example;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.WaitForSelectorState;
import org.junit.jupiter.api.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class v2_id_authorization {
    static Playwright playwright;
    static Browser browser;
    static BrowserContext context;
    static Page page;

    @BeforeAll
    static void setUpAll() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(false));
        context = browser.newContext();
        page = context.newPage();
    }

    @AfterAll
    static void tearDownAll() {
        System.out.println("Тест завершён ✅ (браузер остаётся открытым)");
    }

    @Test
    void loginWithSms() {
        System.out.println("Открываем сайт 1xbet.kz");
        page.navigate("https://1xbet.kz/");

        System.out.println("Жмём 'Войти' в шапке");
        page.waitForTimeout(1000);
        page.click("button#login-form-call");

        System.out.println("Вводим ID");
        page.waitForTimeout(1000);
        String login = ConfigHelper.get("login");
        page.fill("input#auth_id_email", login);

        System.out.println("Вводим пароль");
        page.waitForTimeout(1000);
        String password = ConfigHelper.get("password");
        page.fill("input#auth-form-password", password);

        System.out.println("Жмём 'Войти' в форме авторизации");
        page.waitForTimeout(1000);
        page.locator("button.auth-button:has-text('Войти')").click();

        System.out.println("Теперь решай капчу вручную — я жду появление кнопки 'Выслать код' (до 10 минут)...");
        try {
            page.waitForSelector("button.phone-sms-modal-content__send",
                    new Page.WaitForSelectorOptions()
                            .setTimeout(600_000)
                            .setState(WaitForSelectorState.VISIBLE)
            );
            System.out.println("Кнопка 'Выслать код' появилась ✅");
        } catch (PlaywrightException e) {
            throw new RuntimeException("Кнопка 'Выслать код' не появилась — капча не решена или что-то пошло не так!");
        }

        System.out.println("Ждём модальное окно SMS");
        page.waitForSelector("button:has-text('Выслать код')");

        System.out.println("Жмём 'Выслать код'");
        Locator sendCodeButton = page.locator("button:has-text('Выслать код')");
        try {
            sendCodeButton.click();
            System.out.println("Кнопка 'Выслать код' нажата ✅");
        } catch (Exception e) {
            System.out.println("Первая попытка клика не удалась, пробуем через JS...");
            page.evaluate("document.querySelector(\"button:has-text('Выслать код')\")?.click()");
        }

        System.out.println("Теперь решай капчу вручную — я жду поле для кода (до 10 минут)...");
        try {
            page.waitForSelector("input.phone-sms-modal-code__input",
                    new Page.WaitForSelectorOptions()
                            .setTimeout(600_000)
                            .setState(WaitForSelectorState.VISIBLE)
            );
            System.out.println("Поле для кода появилось! Достаём код из Telegram...");
        } catch (PlaywrightException e) {
            throw new RuntimeException("Поле для ввода кода не появилось — капча не решена или что-то пошло не так!");
        }

        // --- ВЫТАСКИВАЕМ КОД ИЗ TELEGRAM ---
        String code = fetchSmsCodeFromTelegram(60); // 60 секунд таймаут ожидания
        if (code == null || code.isEmpty()) {
            throw new RuntimeException("Telegram: не найдено ни одной sms с кодом!");
        }
        System.out.println("Извлечённый код подтверждения: " + code);

        System.out.println("Возвращаемся на сайт 1xbet.kz");
        page.bringToFront();

        System.out.println("Вводим код подтверждения");
        page.fill("input.phone-sms-modal-code__input", code);

        System.out.println("Жмём 'Подтвердить'");
        page.click("button:has-text('Подтвердить')");

        System.out.println("Авторизация завершена ✅");

        page.waitForTimeout(1000);
        page.click("a.header-lk-box-link[title='Личный кабинет']");

        System.out.println("Пробуем закрыть popup-крестик после входа в ЛК (если он вообще есть)");
        try {
            Locator closeCrossLk = page.locator("div.box-modal_close.arcticmodal-close");
            closeCrossLk.waitFor(new Locator.WaitForOptions().setTimeout(2000).setState(WaitForSelectorState.ATTACHED));
            if (closeCrossLk.isVisible()) {
                closeCrossLk.click();
                System.out.println("Крестик в ЛК найден и нажат ✅");
            } else {
                System.out.println("Крестика в ЛК нет — идём дальше");
            }
        } catch (Exception e) {
            System.out.println("Всплывашки в ЛК или крестика нет, игнорируем и двигаемся дальше");
        }

        System.out.println("Жмём 'Выход'");
        page.waitForTimeout(1000);
        page.click("a.ap-left-nav__item_exit");

        System.out.println("Подтверждаем выход кнопкой 'ОК'");
        page.waitForTimeout(1000);
        page.click("button.swal2-confirm.swal2-styled");

        System.out.println("Выход завершён ✅ (браузер остаётся открытым)");
    }

    // --- УТИЛИТА ДЛЯ ПОЛУЧЕНИЯ КОДА ИЗ TELEGRAM ---
    static String fetchSmsCodeFromTelegram(int timeoutSeconds) {
        String botToken = ConfigHelper.get("telegram.sms.bot.token");
        String chatId = ConfigHelper.get("telegram.sms.chat.id");

        int waited = 0;
        while (waited < timeoutSeconds) {
            String code = tryFetchCode(botToken, chatId);
            if (code != null && !code.isEmpty()) return code;
            try {
                Thread.sleep(2000);
            } catch (InterruptedException ignored) {}
            waited += 2;
            System.out.println("Ожидание SMS-кода в Telegram... " + waited + " сек");
        }
        return null;
    }

    static String tryFetchCode(String botToken, String chatId) {
        try {
            String urlStr = "https://api.telegram.org/bot" + botToken + "/getUpdates";
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();

            JSONObject json = new JSONObject(sb.toString());
            JSONArray messages = json.getJSONArray("result");
            for (int i = messages.length() - 1; i >= 0; i--) {
                JSONObject msg = messages.getJSONObject(i).optJSONObject("message");
                if (msg != null && msg.has("chat")) {
                    JSONObject chatObj = msg.getJSONObject("chat");
                    if (chatId.equals(chatObj.get("id").toString())) {
                        String text = msg.optString("text", "");
                        System.out.println("Проверяем текст из Telegram: " + text);
                        Matcher m = Pattern.compile("\\b\\d{4,8}\\b").matcher(text);
                        if (m.find()) {
                            System.out.println("Извлечённый код: " + m.group());
                            return m.group();
                        } else {
                            System.out.println("Код не найден в этом сообщении!");
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Ошибка при получении SMS-кода из Telegram: " + e);
        }
        return null;
    }
}
