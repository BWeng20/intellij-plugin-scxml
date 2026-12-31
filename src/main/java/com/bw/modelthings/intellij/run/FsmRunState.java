package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.Configuration;
import com.bw.modelthings.intellij.settings.PersistenceService;
import com.bw.modelthings.intellij.settings.RuntimeSettings;
import com.bw.modelthings.intellij.trace.TraceService;
import com.intellij.execution.ExecutionException;
import com.intellij.execution.ExecutionResult;
import com.intellij.execution.Executor;
import com.intellij.execution.configurations.CommandLineState;
import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.executors.DefaultDebugExecutor;
import com.intellij.execution.process.ColoredProcessHandler;
import com.intellij.execution.process.ProcessEvent;
import com.intellij.execution.process.ProcessHandler;
import com.intellij.execution.process.ProcessListener;
import com.intellij.execution.process.ProcessOutputTypes;
import com.intellij.execution.process.ProcessTerminatedListener;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.execution.runners.ProgramRunner;
import com.intellij.openapi.util.Key;
import com.intellij.util.execution.ParametersListUtil;
import com.intellij.util.net.NetUtils;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Starts the process and connects the trace window with it.<br>
 * In debug mode, the process is started without the file. The trace window uploads and starts it, so it can be replaced
 * by a new version while the process is running, and the process doesn't end with the FSM.
 */
class FsmRunState extends CommandLineState
{
	private static final String LOCALHOST = "127.0.0.1";

	private final FsmRunConfiguration _configuration;
	private final boolean _isDebug;
	private int _port;
	private String _token;

	FsmRunState(@NotNull ExecutionEnvironment environment, @NotNull FsmRunConfiguration configuration)
	{
		super(environment);
		_configuration = configuration;
		_isDebug = DefaultDebugExecutor.EXECUTOR_ID.equals(environment.getExecutor()
																	  .getId());
	}

	@Override
	protected @NotNull ProcessHandler startProcess() throws ExecutionException
	{
		FsmRunOptions options = _configuration.getOptions();
		Configuration settings = PersistenceService.getConfiguration(_configuration.getProject());
		try
		{
			_port = options.getTracePort() > 0 ? options.getTracePort() : NetUtils.findAvailableSocketPort();
		}
		catch (IOException e)
		{
			throw new ExecutionException(e);
		}
		_token = options.getToken();
		if (_token.isBlank() && _isDebug)
		{
			// In this mode clients can execute anything, so other users of this computer must not have access.
			_token = UUID.randomUUID()
						 .toString();
		}
		GeneralCommandLine commandLine = _configuration.getRuntime()
													   .createCommandLine(RuntimeSettings.getInstance(), createArguments(options, settings, _isDebug, _port, _token));
		String folder = options.getWorkingDirectory()
							   .isBlank() ? options.getFile()
												   .isBlank() ? _configuration.getProject()
																			  .getBasePath() : new File(options.getFile()).getParent()
				: options.getWorkingDirectory();
		commandLine.setWorkDirectory(folder);

		// Not a "killable" one: these need a second click if the process doesn't handle Ctrl+C.
		ProcessHandler handler = new ColoredProcessHandler(commandLine);
		handler.addProcessListener(new MissingFeatureListener());
		ProcessTerminatedListener.attach(handler);
		return handler;
	}

	/**
	 * Gets the address of the trace server, known after the start of the process.
	 */
	@NotNull String getAddress()
	{
		return LOCALHOST + ":" + _port;
	}

	/**
	 * Gets the token of the trace server, known after the start of the process.
	 */
	@NotNull String getToken()
	{
		return _token;
	}

	/**
	 * Gets the folders to search for included files.
	 */
	private static @NotNull List<Path> getIncludePaths(@NotNull FsmRunOptions options, @NotNull Configuration settings)
	{
		return Stream.concat(Configuration.parsePaths(options.getIncludePaths())
										  .stream(), settings.getIncludePaths()
															 .stream())
					 .distinct()
					 .toList();
	}

	/**
	 * Creates the arguments, they are the same for both runtimes.
	 */
	static @NotNull List<String> createArguments(@NotNull FsmRunOptions options, @NotNull Configuration settings, boolean isDebug,
												 int port, @NotNull String token)
	{
		List<String> arguments = new ArrayList<>(List.of("-trace:port", String.valueOf(port)));
		if (!token.isBlank())
		{
			arguments.addAll(List.of("-trace:token", token));
		}
		String includePaths = getIncludePaths(options, settings).stream()
																.map(Path::toString)
																.collect(Collectors.joining(File.pathSeparator));
		if (!includePaths.isEmpty())
		{
			arguments.addAll(List.of("-includePaths", includePaths));
		}
		if (isDebug)
		{
			// Same access as without debugging, by default uploaded files are limited.
			for (String option : List.of("-access:folders", "-access:web", "-access:events"))
			{
				arguments.addAll(List.of(option, "all"));
			}
		}
		arguments.addAll(ParametersListUtil.parse(options.getArguments()));
		if (!isDebug && !options.getFile()
								.isBlank())
		{
			arguments.add(options.getRunName()
								 .isBlank() ? options.getFile() : options.getRunName() + "=" + options.getFile());
		}
		return arguments;
	}

	@Override
	public @NotNull ExecutionResult execute(@NotNull Executor executor, @NotNull ProgramRunner<?> runner) throws ExecutionException
	{
		ExecutionResult result = super.execute(executor, runner);
		FsmRunOptions options = _configuration.getOptions();
		String file = options.getFile();
		try
		{
			TraceService.getInstance(_configuration.getProject())
						.showProcess(_configuration.getName(), getAddress(), _token, result.getProcessHandler(), executor,
								file.isBlank() ? null : Path.of(file), options.getRunName(),
								getIncludePaths(options, PersistenceService.getConfiguration(_configuration.getProject())), _isDebug);
		}
		catch (RuntimeException e)
		{
			// Without a console nobody could stop it.
			result.getProcessHandler()
				  .destroyProcess();
			throw e;
		}
		return result;
	}

	/**
	 * By default, ruFSM is built without the trace server.
	 */
	private static final class MissingFeatureListener implements ProcessListener
	{
		@Override
		public void onTextAvailable(@NotNull ProcessEvent event, @NotNull Key outputType)
		{
			if (event.getText()
					 .contains("Unknown option '-trace:port'"))
			{
				event.getProcessHandler()
					 .notifyTextAvailable(ScXmlSdkBundle.message("run.error.traceServer", FsmRuntime.INSTALL_RUST) + "\n",
							 ProcessOutputTypes.SYSTEM);
			}
		}
	}
}
