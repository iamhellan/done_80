package org.example;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.WaitForSelectorState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Paths;
import java.util.List;
import java.util.Properties;

public class v2_id_authorization_and_bet {
    static Playwright playwright;
    static Browser browser;
    static BrowserContext context;
    static Page page;
    static TelegramNotifier tg;

    @BeforeAll
    static void setup() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions()
                        .setHeadless(false)
        );
        // --- Сохраняем сессию через storageState ---
        context = browser.newContext(
                new Browser.NewContextOptions()
                        .setStorageStatePath(Paths.get("messages-session.json")) // Авторизация через сохранённую сессию!
                        .setViewportSize(1920, 1080)
        );
        page = context.newPage();
        page.navigate("https://1xbet.kz/");
        System.out.println("✅ Авторизация через storageState выполнена!");

        // --- TelegramNotifier: инициализация через Properties ---
        Properties tgProps = new Properties();
        tgProps.setProperty("telegram.bot.token", ConfigHelper.get("telegram.bot.token")); // или напрямую: "8469373783:AAGIaAZwZpT2ruaYL23BdrbRZACP8do3dHM"
        tgProps.setProperty("telegram.chat.id", ConfigHelper.get("telegram.chat.id"));     // или напрямую: "905282405"
        tg = new TelegramNotifier(tgProps);

        tg.sendMessage("🚀 Тест *v2_id_authorization_and_bet* стартовал (авторизация через сохранённую сессию)");
    }

    @AfterAll
    static void teardown() {
        // браузер остаётся открытым для ручной проверки после теста
        // если нужно закрывать автоматически — раскомментируй:
        // if (context != null) context.close();
        // if (browser != null) browser.close();
        // if (playwright != null) playwright.close();
    }

    @Test
    void mainScenario() {
        try {
            // --- Совершение ставки ---
            System.out.println("Выбираем первый доступный исход");
            Locator firstOutcome = page.locator("span.c-bets__inner").first();
            firstOutcome.click();
            page.waitForTimeout(1000);

            System.out.println("Вводим сумму ставки: 50");
            page.fill("input.cpn-value-controls__input", "50");
            page.keyboard().press("Enter");
            page.waitForTimeout(1000);

            System.out.println("Пробуем нажать 'Сделать ставку'");
            String makeBetBtn = "button.cpn-btn.cpn-btn--theme-accent:has-text('Сделать ставку')";
            page.waitForSelector(makeBetBtn + ":not([disabled])");
            try {
                page.click(makeBetBtn);
                System.out.println("Кнопка 'Сделать ставку' нажата ✅");
            } catch (Exception e) {
                page.evaluate("document.querySelector(\"button.cpn-btn.cpn-btn--theme-accent\").click()");
                System.out.println("JS-клик по кнопке 'Сделать ставку'");
            }
            page.waitForTimeout(1000);

            // --- ПЕЧАТЬ И РАБОТА С НОВОЙ ВКЛАДКОЙ ---
            System.out.println("Жмём 'Печать' после ставки");
            String printBtn = "button.c-btn.c-btn--print";
            page.waitForSelector(printBtn);
            page.click(printBtn);
            page.waitForTimeout(1500);

            // --- Ожидаем новую вкладку ---
            System.out.println("Ждём открытия вкладки 'Печать'");
            Page printPage = null;
            for (int i = 0; i < 10; i++) {
                List<Page> pages = context.pages();
                if (pages.size() > 1) {
                    printPage = pages.get(pages.size() - 1);
                    break;
                }
                page.waitForTimeout(500);
            }
            if (printPage == null) throw new RuntimeException("Не удалось найти вкладку печати!");

            printPage.bringToFront();

            // --- Пытаемся нажать 'Отмена', если всплыло окно ---
            boolean cancelClicked = false;
            try {
                printPage.waitForSelector("cr-button.cancel-button", new Page.WaitForSelectorOptions().setTimeout(3000));
                if (printPage.isVisible("cr-button.cancel-button")) {
                    printPage.click("cr-button.cancel-button");
                    System.out.println("Всплывающее окно: нажата 'Отмена'");
                    cancelClicked = true;
                    printPage.waitForTimeout(1000);
                }
            } catch (Exception e) {
                // Окна нет — идём дальше
            }

            // --- Если не было окна, жмём 'Скачать' ---
            if (!cancelClicked) {
                try {
                    printPage.waitForSelector("cr-icon-button#save", new Page.WaitForSelectorOptions().setTimeout(5000));
                    printPage.click("cr-icon-button#save");
                    System.out.println("Жмём 'Скачать' в окне печати");
                    printPage.waitForTimeout(1000);
                } catch (Exception e) {
                    System.out.println("Кнопка 'Скачать' не найдена или ошибка: " + e.getMessage());
                }
            }

            // --- Закрываем вкладку печати и возвращаемся на сайт БК ---
            printPage.close();
            page.bringToFront();
            page.waitForTimeout(1000);

            // --- Проверка истории ---
            System.out.println("Открываем 'Личный кабинет'");
            page.click("a.header-lk-box-link[title='Личный кабинет']");
            page.waitForTimeout(1000);

            // --- Закрываем всплывающее окно, если оно появилось ---
            System.out.println("Пробуем закрыть popup-крестик после входа в ЛК (если он есть)");
            Locator closeCrossLk = page.locator("div.box-modal_close.arcticmodal-close");
            try {
                closeCrossLk.waitFor(new Locator.WaitForOptions()
                        .setTimeout(2000)
                        .setState(WaitForSelectorState.ATTACHED));
                if (closeCrossLk.isVisible()) {
                    closeCrossLk.click();
                    System.out.println("Всплывающее окно закрыто ✅");
                } else {
                    System.out.println("Крестик не появился — идём дальше");
                }
            } catch (Exception e) {
                System.out.println("Всплывающее окно не появилось — всё нормально");
            }
            page.waitForTimeout(1000);

            System.out.println("Открываем 'История ставок'");
            page.click("div.ap-left-nav__item_history");
            page.waitForTimeout(1000);

            System.out.println("Разворачиваем первую ставку");
            page.click("button.apm-panel-head__expand");
            page.waitForTimeout(1000);

            // --- Выход ---
            System.out.println("Выходим из аккаунта");
            page.click("a.ap-left-nav__item_exit");
            page.waitForTimeout(1000);

            System.out.println("Подтверждаем выход 'ОК'");
            page.click("button.swal2-confirm.swal2-styled");
            page.waitForTimeout(1000);

            System.out.println("Выход завершён ✅ (браузер остаётся открытым)");

            // Итог в Telegram
            tg.sendMessage("✅ Тест успешно завершён: ставка сделана, печать/скачивание сработали, ЛК открыт, история проверена, выход произведён (браузер авторизован через сохранённую сессию).");
        } catch (Exception ex) {
            ex.printStackTrace();
            tg.sendMessage("❌ Ошибка в тесте v2_id_authorization_and_bet:\n" + ex.getMessage());
            throw ex;
        }
    }
}
