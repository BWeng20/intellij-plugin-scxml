package com.bw.modelthings.intellij.run;

import com.intellij.execution.configurations.LocatableRunConfigurationOptions;
import com.intellij.openapi.components.StoredProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The stored values of a run configuration.
 */
public class FsmRunOptions extends LocatableRunConfigurationOptions
{
	private final StoredProperty<String> _file = string("").provideDelegate(this, "file");
	private final StoredProperty<String> _runName = string("").provideDelegate(this, "runName");
	private final StoredProperty<String> _includePaths = string("").provideDelegate(this, "includePaths");
	private final StoredProperty<Integer> _tracePort = property(0).provideDelegate(this, "tracePort");
	private final StoredProperty<String> _token = string("").provideDelegate(this, "token");
	private final StoredProperty<String> _arguments = string("").provideDelegate(this, "arguments");
	private final StoredProperty<String> _workingDirectory = string("").provideDelegate(this, "workingDirectory");

	private @NotNull String get(@NotNull StoredProperty<String> property)
	{
		String value = property.getValue(this);
		return value == null ? "" : value;
	}

	/**
	 * Gets the SCXML file, can be empty.
	 */
	public @NotNull String getFile()
	{
		return get(_file);
	}

	/**
	 * Sets the SCXML file.
	 */
	public void setFile(@Nullable String file)
	{
		_file.setValue(this, file);
	}

	/**
	 * Gets the name of the run, can be empty.
	 */
	public @NotNull String getRunName()
	{
		return get(_runName);
	}

	/**
	 * Sets the name of the run. Other programs can use it to send events.
	 */
	public void setRunName(@Nullable String name)
	{
		_runName.setValue(this, name);
	}

	/**
	 * Gets additional folders for included files, separated by the path separator of the system.
	 */
	public @NotNull String getIncludePaths()
	{
		return get(_includePaths);
	}

	/**
	 * Sets additional folders for included files.
	 */
	public void setIncludePaths(@Nullable String includePaths)
	{
		_includePaths.setValue(this, includePaths);
	}

	/**
	 * Gets the port of the trace server, 0 for any free port.
	 */
	public int getTracePort()
	{
		return _tracePort.getValue(this);
	}

	/**
	 * Sets the port of the trace server.
	 */
	public void setTracePort(int port)
	{
		_tracePort.setValue(this, port);
	}

	/**
	 * Gets the token clients need to connect, can be empty.
	 */
	public @NotNull String getToken()
	{
		return get(_token);
	}

	/**
	 * Sets the token.
	 */
	public void setToken(@Nullable String token)
	{
		_token.setValue(this, token);
	}

	/**
	 * Gets additional options for the program.
	 */
	public @NotNull String getArguments()
	{
		return get(_arguments);
	}

	/**
	 * Sets additional options for the program.
	 */
	public void setArguments(@Nullable String arguments)
	{
		_arguments.setValue(this, arguments);
	}

	/**
	 * Gets the working directory. If empty, the folder of the file is used.
	 */
	public @NotNull String getWorkingDirectory()
	{
		return get(_workingDirectory);
	}

	/**
	 * Sets the working directory.
	 */
	public void setWorkingDirectory(@Nullable String workingDirectory)
	{
		_workingDirectory.setValue(this, workingDirectory);
	}
}
