package testinfra.tests;

import com.applitools.eyes.selenium.Eyes;
import com.applitools.eyes.selenium.fluent.Target;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import testinfra.framework.EyesExtension;

// site/login.html is the page that pull requests change in the baseline-merge trial (README.md): one changes its
// header (the logo), another its footer (the credentials box). Each test is its own Eyes baseline, so a merge shows
// each case:
//   whole page   changed by both pull requests
//   header       changed by the header pull request only
//   footer       changed by the footer pull request only
@ExtendWith(EyesExtension.class)
@DisplayName("Login page")
class LoginPageTest {
  @Test
  @DisplayName("whole page")
  void wholePage(WebDriver driver, Eyes eyes) {
    open(driver);
    eyes.check("Login", Target.window().fully());
  }

  @Test
  @DisplayName("header")
  void header(WebDriver driver, Eyes eyes) {
    open(driver);
    eyes.check("Header", Target.region(By.className("login_logo")));
  }

  @Test
  @DisplayName("footer")
  void footer(WebDriver driver, Eyes eyes) {
    open(driver);
    eyes.check("Footer", Target.region(By.cssSelector("[data-test='login-credentials-container']")));
  }

  /** Opens site/login.html, then waits for its web fonts, which change how text renders. */
  private static void open(WebDriver driver) {
    driver.get(Path.of("site", "login.html").toAbsolutePath().toUri().toString());
    ((JavascriptExecutor) driver).executeAsyncScript("document.fonts.ready.then(arguments[arguments.length - 1])");
  }
}

this line is not Java
