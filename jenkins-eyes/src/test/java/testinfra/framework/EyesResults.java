package testinfra.framework;

import com.applitools.eyes.TestResultContainer;
import com.applitools.eyes.TestResults;
import com.applitools.eyes.TestResultsSummary;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestPlan;

/**
 * Ends the run by waiting for every Eyes result still being processed, then prints them with the batch link
 * (registered in META-INF/services, so it also runs from an IDE). Without the wait, the JVM could exit before the
 * last sessions reach Eyes. It only reports: differences are judged by the test (locally) or the Jenkins plugin.
 */
public class EyesResults implements TestExecutionListener {
  @Override
  public void testPlanExecutionFinished(TestPlan testPlan) {
    TestResultsSummary summary = EyesExtension.allResults();
    if (summary == null || summary.size() == 0) return;

    Map<String, Integer> counts = new LinkedHashMap<>();
    String batchUrl = null;
    StringBuilder lines = new StringBuilder();
    for (TestResultContainer container : summary) {
      TestResults result = container.getTestResults();
      if (result == null) { // the session never reached Eyes, e.g. the key is wrong: the test's own error says why
        counts.merge("error", 1, Integer::sum);
        continue;
      }
      String status = Boolean.TRUE.equals(result.isNew()) ? "new" : result.isAborted() ? "aborted" : result.getStatus().name().toLowerCase();
      counts.merge(status, 1, Integer::sum);
      if (batchUrl == null) batchUrl = result.getAppUrls().getBatch();
      lines.append(String.format("%n  %-10s %s | %s %s", status, result.getName(), result.getHostApp(), result.getHostDisplaySize()));
    }
    System.out.println("\nApplitools Eyes: " + counts.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).collect(Collectors.joining(", "))
        + lines + (batchUrl == null ? "" : "\n  " + batchUrl));
  }
}
