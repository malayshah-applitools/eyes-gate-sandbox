package testinfra.framework;

import com.applitools.eyes.BatchInfo;
import com.applitools.eyes.EyesRunner;
import com.applitools.eyes.RectangleSize;
import com.applitools.eyes.TestResults;
import com.applitools.eyes.TestResultsStatus;
import com.applitools.eyes.TestResultsSummary;
import com.applitools.eyes.config.Configuration;
import com.applitools.eyes.selenium.ClassicRunner;
import com.applitools.eyes.selenium.Eyes;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

/**
 * Gives each test a Chrome ({@code WebDriver} parameter) and an Applitools Eyes session ({@code Eyes} parameter).
 *
 * <p>Nothing about Eyes is configured here but the app name. The key, server, batch and Eyes branch come from the
 * {@code APPLITOOLS_*} environment variables that the Applitools Jenkins plugin sets inside its {@code applitools { }}
 * block. Run locally, the SDK reads {@code APPLITOOLS_API_KEY} from the shell, and the run gets a batch of its own.
 *
 * <p>Visual differences: in Jenkins, the plugin judges them and reports them on the pull request, where they wait for
 * review. A failed build would get there first, so a test only ends its Eyes session there, without waiting for its
 * results. Run locally, a test waits for its own results and fails on differences, with a link to each.
 */
public final class EyesExtension implements BeforeEachCallback, AfterEachCallback, ParameterResolver {
  /** The Eyes app: the Jenkinsfile's expectApps names it, so the gate fails if this suite reports nothing. */
  public static final String APP_NAME = "Swag Labs (Selenium Jenkins)";

  /** Set by the Applitools Jenkins plugin inside its applitools { } block. */
  static final boolean JENKINS_MANAGED = System.getenv("APPLITOOLS_JENKINS_MANAGED") != null;

  private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(EyesExtension.class);

  /** Viewport of every check, so the browser has one baseline. */
  private static final RectangleSize VIEWPORT = new RectangleSize(1280, 720);

  /**
   * One batch for the run. With no name, BatchInfo takes the plugin's: APPLITOOLS_BATCH_ID, _NAME and _SEQUENCE.
   * A name set here would replace the plugin's.
   */
  private static final BatchInfo BATCH = new BatchInfo();

  /** The run's runner, shared by every test; started by the first test that uses Eyes. */
  private static EyesRunner runner;

  /** What a test holds, in its ExtensionContext store. */
  private static final class Session {
    final WebDriver driver;
    Eyes eyes;

    Session(WebDriver driver) {
      this.driver = driver;
    }
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    ChromeOptions options = new ChromeOptions();
    if (System.getenv("HEADED") == null) options.addArguments("--headless=new");
    context.getStore(NAMESPACE).put(Session.class, new Session(new ChromeDriver(options)));
  }

  @Override
  public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
    Class<?> type = parameter.getParameter().getType();
    return type == WebDriver.class || type == Eyes.class;
  }

  @Override
  public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
    Session session = context.getStore(NAMESPACE).get(Session.class, Session.class);
    if (parameter.getParameter().getType() == WebDriver.class) return session.driver;
    // Opened on first use, so tests that don't ask for Eyes never open a visual session.
    if (session.eyes == null) {
      session.eyes = new Eyes(runner());
      session.eyes.setConfiguration(new Configuration().setBatch(BATCH));
      session.eyes.open(session.driver, APP_NAME, testName(context), VIEWPORT);
    }
    return session.eyes;
  }

  @Override
  public void afterEach(ExtensionContext context) {
    Session session = context.getStore(NAMESPACE).remove(Session.class, Session.class);
    if (session == null) return; // the browser didn't start
    boolean testFailed = context.getExecutionException().isPresent();
    try {
      if (session.eyes == null) return; // the test didn't use Eyes
      // A test that failed on its own reports that failure; its visual session is discarded, not judged.
      if (testFailed) session.eyes.abortAsync();
      else session.eyes.closeAsync();
    } finally {
      session.driver.quit();
    }
    // In Jenkins, EyesResults waits for every result at the end of the run, and the plugin judges them.
    if (session.eyes != null && !testFailed && !JENKINS_MANAGED) failOnDifferences(session.eyes.getResults(false));
  }

  /** Every result of the run, once Eyes has processed them all; null when no test used Eyes. Never throws on differences. */
  static synchronized TestResultsSummary allResults() {
    return runner == null ? null : runner.getAllTestResults(false);
  }

  private static synchronized EyesRunner runner() {
    if (runner == null) runner = new ClassicRunner();
    return runner;
  }

  /** Fails the test when any of its results differs from the baseline. A new test passes: its checks became the baseline. */
  private static void failOnDifferences(List<TestResults> results) {
    List<TestResults> differences = results.stream()
        .filter(result -> result.getStatus() != TestResultsStatus.Passed && !Boolean.TRUE.equals(result.isNew()))
        .toList();
    if (differences.isEmpty()) return;
    throw new AssertionError("Eyes found visual differences. Review them, then accept or fix:\n" + differences.stream()
        .map(result -> "  " + result.getHostApp() + " " + result.getHostDisplaySize() + ": " + result.getMismatches()
            + " of " + result.getSteps() + " checks differ (" + result.getStatus() + ") " + result.getUrl())
        .collect(Collectors.joining("\n")));
  }

  /** "Login page > login form": the class's display name, then the test's. */
  private static String testName(ExtensionContext context) {
    return context.getParent().map(ExtensionContext::getDisplayName).orElseThrow() + " > " + context.getDisplayName();
  }
}
