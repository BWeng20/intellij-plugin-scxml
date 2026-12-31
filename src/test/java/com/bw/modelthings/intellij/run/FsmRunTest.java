package com.bw.modelthings.intellij.run;

import com.bw.fsm.ui.TraceClient;
import com.bw.modelthings.intellij.settings.Configuration;
import com.bw.modelthings.intellij.settings.RuntimeSettings;
import com.intellij.execution.Executor;
import com.intellij.execution.actions.ConfigurationContext;
import com.intellij.execution.executors.DefaultDebugExecutor;
import com.intellij.execution.executors.DefaultRunExecutor;
import com.intellij.execution.process.CapturingProcessAdapter;
import com.intellij.execution.process.OSProcessHandler;
import com.intellij.execution.configurations.RuntimeConfigurationException;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.execution.runners.ExecutionEnvironmentBuilder;
import com.intellij.openapi.util.JDOMUtil;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.execution.ParametersListUtil;
import com.intellij.util.ui.UIUtil;
import org.jdom.Element;

import javax.swing.JLabel;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Executes FSMs with the real runtimes.
 */
public class FsmRunTest extends BasePlatformTestCase
{
	/**
	 * Ends if it gets the event "stop".
	 */
	private static final String TEXT = """
			<scxml xmlns="http://www.w3.org/2005/07/scxml" version="1.0" datamodel="rfsm-expression" initial="first">
			    <state id="first"><transition event="stop" target="end"/></state>
			    <final id="end"/>
			</scxml>
			""";

	private Path _file;

	@Override
	protected void setUp() throws Exception
	{
		super.setUp();
		_file = Files.createTempFile("fsm", ".scxml");
		Files.writeString(_file, TEXT);
		RuntimeSettings settings = RuntimeSettings.getInstance();
		settings._javaRuntime = System.getProperty("fsm.runtime");
		settings._rustRuntime = System.getProperty("rufsm");
	}

	@Override
	protected void tearDown() throws Exception
	{
		try
		{
			RuntimeSettings.getInstance()
						   .loadState(new RuntimeSettings());
			Files.deleteIfExists(_file);
		}
		catch (Throwable e)
		{
			addSuppressedException(e);
		}
		finally
		{
			super.tearDown();
		}
	}

	private FsmRunConfiguration createConfiguration(FsmRuntime runtime)
	{
		FsmRunConfiguration configuration = new FsmRunConfiguration(getProject(), FsmConfigurationType.getFactory(runtime), runtime);
		configuration.getOptions()
					 .setFile(_file.toString());
		configuration.setGeneratedName();
		return configuration;
	}

	public void testArguments()
	{
		FsmRunOptions options = createConfiguration(FsmRuntime.JAVA).getOptions();
		options.setIncludePaths("a" + File.pathSeparator + "b");
		options.setArguments("-error:limit 5");
		assertEquals(List.of("-trace:port", "1234", "-includePaths", "a" + File.pathSeparator + "b", "-error:limit", "5", _file.toString()),
				FsmRunState.createArguments(options, new Configuration(), false, 1234, ""));
		// The file is started by the trace client.
		assertEquals("-trace:port 1234 -trace:token t -includePaths " + ParametersListUtil.join("a" + File.pathSeparator + "b")
						+ " -access:folders all -access:web all -access:events all -error:limit 5",
				ParametersListUtil.join(FsmRunState.createArguments(options, new Configuration(), true, 1234, "t")));
	}

	public void testNameOfRun() throws Exception
	{
		FsmRunConfiguration configuration = createConfiguration(FsmRuntime.JAVA);
		FsmRunOptions options = configuration.getOptions();
		options.setRunName("b\u00e4r_1.a-b");
		configuration.checkConfiguration();
		assertEquals("b\u00e4r_1.a-b=" + _file, FsmRunState.createArguments(options, new Configuration(), false, 1234, "")
															  .getLast());
		assertFalse(FsmRunState.createArguments(options, new Configuration(), true, 1234, "")
							   .toString()
							   .contains("b\u00e4r"));
		for (String wrong : List.of("a b", "a=b", "a/b"))
		{
			options.setRunName(wrong);
			assertThrows(RuntimeConfigurationException.class, configuration::checkConfiguration);
		}
	}

	public void testConfigurationIsStored() throws Exception
	{
		FsmRunConfiguration configuration = createConfiguration(FsmRuntime.RUST);
		configuration.getOptions()
					 .setTracePort(4711);
		configuration.getOptions()
					 .setRunName("demo");
		assertTrue(configuration.getName(), configuration.getName()
														 .endsWith(" (ruFSM)"));
		configuration.checkConfiguration();

		Element element = new Element("configuration");
		configuration.writeExternal(element);
		FsmRunConfiguration copy = createConfiguration(FsmRuntime.RUST);
		copy.getOptions()
			.setFile("");
		copy.readExternal(element);
		assertEquals(JDOMUtil.write(element), _file.toString(), copy.getOptions()
																	.getFile());
		assertEquals(4711, copy.getOptions()
							   .getTracePort());
		assertEquals("demo", copy.getOptions()
								 .getRunName());
	}

	public void testContextMenuCreatesConfigurations()
	{
		PsiFile file = myFixture.configureByText("light.scxml", TEXT);
		List<String> names = new ConfigurationContext(file).createConfigurationsFromContext()
														   .stream()
														   .map(created -> created.getConfiguration()
																				  .getName())
														   .sorted()
														   .toList();
		assertEquals(List.of("light (javaFSM)", "light (ruFSM)"), names);
		PsiFile other = myFixture.configureByText("light.xml", TEXT);
		assertNull(new ConfigurationContext(other).createConfigurationsFromContext());
	}

	public void testRunWithJava() throws Exception
	{
		execute(FsmRuntime.JAVA, DefaultRunExecutor.getRunExecutorInstance());
	}

	public void testDebugWithJava() throws Exception
	{
		execute(FsmRuntime.JAVA, DefaultDebugExecutor.getDebugExecutorInstance());
	}

	public void testRunWithRust() throws Exception
	{
		execute(FsmRuntime.RUST, DefaultRunExecutor.getRunExecutorInstance());
	}

	public void testDebugWithRust() throws Exception
	{
		execute(FsmRuntime.RUST, DefaultDebugExecutor.getDebugExecutorInstance());
	}

	private void execute(FsmRuntime runtime, Executor executor) throws Exception
	{
		if (runtime == FsmRuntime.RUST && System.getProperty("rufsm")
												.isEmpty())
		{
			System.out.println("Skipped, use -Prufsm=<program>");
			return;
		}
		FsmRunConfiguration configuration = createConfiguration(runtime);
		configuration.getOptions()
					 .setRunName("demo");
		ExecutionEnvironment environment = new ExecutionEnvironmentBuilder(getProject(), executor).runProfile(configuration)
																								  .runner(new FsmProgramRunner())
																								  .build();
		boolean isDebug = executor instanceof DefaultDebugExecutor;
		FsmRunState state = new FsmRunState(environment, configuration);
		OSProcessHandler handler = (OSProcessHandler) state.startProcess();
		CapturingProcessAdapter output = new CapturingProcessAdapter();
		handler.addProcessListener(output);
		handler.startNotify();
		TraceClient client = new TraceClient(false);
		try
		{
			client.connectWhenAvailable(state.getAddress(), state.getToken(), isDebug ? () -> client.uploadAndStart(_file, "demo", "") : null);
			waitFor(output, () -> client.isReady() && output.getOutput()
															.getStdout()
															.contains("Enter <first>"));
			// A new version replaces the running one.
			Files.writeString(_file, TEXT.replace("\"first\"", "\"second\""));
			client.uploadAndStart(_file, "demo", "");
			waitFor(output, () -> output.getOutput()
										.getStdout()
										.contains("Exit <first>") && output.getOutput()
																		   .getStdout()
																		   .contains("Enter <second>"));
			// It still has its name.
			waitFor(output, () -> UIUtil.findComponentsOfType(client, JLabel.class)
										.stream()
										.anyMatch(label -> label.getText() != null && label.getText()
																							.matches("Run #\\d+ demo \\(.*")));
			assertFalse(handler.isProcessTerminated());
			handler.destroyProcess();
			waitFor(output, handler::isProcessTerminated);
			waitFor(output, () -> !client.isReady());
		}
		finally
		{
			client.disconnect();
			handler.destroyProcess();
			handler.waitFor(5000);
		}
	}

	private static void waitFor(CapturingProcessAdapter output, java.util.function.BooleanSupplier condition)
	{
		try
		{
			PlatformTestUtil.waitWithEventsDispatching("Timeout", condition, 12);
		}
		catch (AssertionError e)
		{
			throw new AssertionError(e.getMessage() + "\n" + output.getOutput()
																   .getStdout() + output.getOutput()
																						.getStderr(), e);
		}
	}
}
