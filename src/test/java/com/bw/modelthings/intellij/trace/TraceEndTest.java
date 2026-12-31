package com.bw.modelthings.intellij.trace;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.run.FsmRuntime;
import com.bw.modelthings.intellij.settings.RuntimeSettings;
import com.intellij.execution.executors.DefaultRunExecutor;
import com.intellij.execution.process.OSProcessHandler;
import com.intellij.openapi.util.Disposer;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.EditorNotificationPanel;
import com.intellij.util.ui.UIUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Checks that the trace window shows why a program has ended.
 */
public class TraceEndTest extends BasePlatformTestCase
{
	private static final String TEXT = """
			<scxml xmlns="http://www.w3.org/2005/07/scxml" version="1.0" datamodel="rfsm-expression" initial="a">
			    <state id="a"><transition %s target="%s"/></state>
			    <final id="end"/>
			</scxml>
			""";

	private Path _file;
	private OSProcessHandler _process;

	@Override
	protected void setUp() throws Exception
	{
		super.setUp();
		_file = Files.createTempFile("fsm", ".scxml");
		RuntimeSettings.getInstance()._javaRuntime = System.getProperty("fsm.runtime");
	}

	@Override
	protected void tearDown() throws Exception
	{
		try
		{
			_process.destroyProcess();
			_process.waitFor(5000);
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

	private TracePanel start(String event, String target) throws Exception
	{
		Files.writeString(_file, TEXT.formatted(event, target));
		_process = new OSProcessHandler(FsmRuntime.JAVA.createCommandLine(RuntimeSettings.getInstance(), List.of(_file.toString())));
		TracePanel panel = new TracePanel(getProject(), _process, _file, "", List.of());
		Disposer.register(getTestRootDisposable(), panel);
		panel.watchProcess(DefaultRunExecutor.getRunExecutorInstance());
		assertNull(UIUtil.findComponentOfType(panel, EditorNotificationPanel.class));
		_process.startNotify();
		return panel;
	}

	private static void waitForMessage(TracePanel panel, String expected)
	{
		PlatformTestUtil.waitWithEventsDispatching("No message",
				() -> UIUtil.findComponentOfType(panel, EditorNotificationPanel.class) != null, 15);
		assertEquals(expected, UIUtil.findComponentOfType(panel, EditorNotificationPanel.class)
									 .getText());
	}

	public void testFailedStart() throws Exception
	{
		waitForMessage(start("event=\"e\"", "unknown"), ScXmlSdkBundle.message("trace.ended.error", "1"));
	}

	public void testEndOfStateMachine() throws Exception
	{
		waitForMessage(start("", "end"), ScXmlSdkBundle.message("trace.ended"));
	}

	public void testStoppedByUser() throws Exception
	{
		TracePanel panel = start("event=\"e\"", "end");
		_process.destroyProcess();
		waitForMessage(panel, ScXmlSdkBundle.message("trace.ended.stopped"));
	}
}
