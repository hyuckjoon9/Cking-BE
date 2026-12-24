package kr.co.cking.support;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 테스트 클래스 하나가 끝날 때마다 JaCoCo 실행 데이터를 파일로 덤프하고 리셋한다.
 * 클래스별로 어떤 운영 코드를 실행했는지 알기 위한 측정 도구이며, 에이전트가 없으면(-Pcoverage가 아니면) 아무것도 하지 않는다.
 * Spring 컨텍스트는 캐시되어 처음 쓰는 클래스에서만 기동되므로, 기동 중 실행된 설정·빈 코드는 그 클래스의 데이터에 잡힌다.
 */
public class PerClassCoverageListener implements TestExecutionListener {

    private final Object agent = findAgent();
    private final Path dir = Path.of(System.getProperty("cking.coverage.dir", "build/coverage-per-class"));
    private TestPlan plan;

    private static Object findAgent() {
        try {
            return Class.forName("org.jacoco.agent.rt.RT").getMethod("getAgent").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {
        plan = testPlan;
        if (agent != null) {
            dumpAndReset(); // JVM 시작과 플랜 구성 중 실행된 코드를 버린다.
            try { Files.createDirectories(dir); } catch (IOException e) { throw new IllegalStateException(e); }
        }
    }

    @Override
    public void executionFinished(TestIdentifier id, TestExecutionResult result) {
        if (agent == null || !id.isContainer() || !(id.getSource().orElse(null) instanceof ClassSource source)) return;
        boolean nested = plan.getParent(id).flatMap(TestIdentifier::getSource).orElse(null) instanceof ClassSource;
        if (nested) return;
        byte[] data = dumpAndReset();
        try {
            Files.write(dir.resolve(source.getClassName() + ".exec"), data);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 지금까지의 실행 데이터를 돌려주고 에이전트의 기록을 비운다. */
    private byte[] dumpAndReset() {
        try {
            Class<?> iAgent = Class.forName("org.jacoco.agent.rt.IAgent");
            Method m = iAgent.getMethod("getExecutionData", boolean.class);
            return (byte[]) m.invoke(agent, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
