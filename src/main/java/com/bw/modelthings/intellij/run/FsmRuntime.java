package com.bw.modelthings.intellij.run;

import com.bw.modelthings.intellij.ScXmlSdkBundle;
import com.bw.modelthings.intellij.settings.Configuration;
import com.intellij.execution.ExecutionException;
import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.configurations.PathEnvironmentVariableUtil;
import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.openapi.extensions.PluginId;
import com.intellij.openapi.util.SystemInfo;
import com.intellij.util.SystemProperties;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * The programs that can execute FSMs. Both have the same options and the same trace protocol.
 */
public enum FsmRuntime
{
	/**
	 * The Java implementation. It is part of this plugin.
	 */
	JAVA("javaFSM")
			{
				@Override
				@NotNull GeneralCommandLine createCommandLine(@NotNull Configuration settings) throws ExecutionException
				{
					Path home = Path.of(settings._javaHome.isBlank() ? SystemProperties.getJavaHome() : settings._javaHome.trim());
					Path java = home.resolve("bin")
									.resolve(SystemInfo.isWindows ? "java.exe" : "java");
					if (!Files.isRegularFile(java))
					{
						throw new ExecutionException(ScXmlSdkBundle.message("run.error.java", java));
					}
					return new GeneralCommandLine(java.toString(),
							"-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
							// Used by GraalJS
							"--enable-native-access=ALL-UNNAMED", "-Dpolyglot.engine.WarnInterpreterOnly=false",
							"-cp", getLibraries(settings) + File.separator + "*", "com.bw.fsm.server.Main");
				}
			},

	/**
	 * The Rust implementation, has to be installed by the user.
	 */
	RUST("ruFSM")
			{
				@Override
				@NotNull GeneralCommandLine createCommandLine(@NotNull Configuration settings) throws ExecutionException
				{
					Path program = settings._rustRuntime.isBlank() ? findCargoProgram("rufsm") : Path.of(settings._rustRuntime.trim());
					if (program != null && Files.isRegularFile(program.resolve("Cargo.toml")))
					{
						Path cargo = findCargoProgram("cargo");
						if (cargo == null)
						{
							throw new ExecutionException(ScXmlSdkBundle.message("run.error.cargo"));
						}
						return new GeneralCommandLine(cargo.toString(), "run", "--release",
								"--manifest-path", program.resolve("Cargo.toml")
														  .toString(),
								"--features", RUST_FEATURES, "--bin", "rufsm", "--");
					}
					if (program == null || !Files.isRegularFile(program))
					{
						throw new ExecutionException(ScXmlSdkBundle.message("run.error.rust", INSTALL_RUST));
					}
					return new GeneralCommandLine(program.toString());
				}
			};

	private static final String PLUGIN_ID = "com.bw.idea.scxml";

	/**
	 * The trace server is not part of the default features.
	 */
	private static final String RUST_FEATURES = "TraceServer,WebSocketEventIOProcessor";

	/**
	 * The command to install the Rust implementation.
	 */
	static final String INSTALL_RUST = "cargo install ruFsm --features " + RUST_FEATURES;

	private final String _title;

	FsmRuntime(@NotNull String title)
	{
		_title = title;
	}

	/**
	 * Gets the name of the implementation.
	 */
	public @NotNull String getTitle()
	{
		return _title;
	}

	/**
	 * Creates the command to start the program, without the options for FSMs.
	 *
	 * @throws ExecutionException If the program is not installed.
	 */
	abstract @NotNull GeneralCommandLine createCommandLine(@NotNull Configuration settings) throws ExecutionException;

	/**
	 * Creates the command to start the program.
	 *
	 * @param settings The settings of the project.
	 * @param options  The options for the program.
	 * @throws ExecutionException If the program is not installed.
	 */
	public @NotNull GeneralCommandLine createCommandLine(@NotNull Configuration settings, @NotNull Iterable<String> options)
			throws ExecutionException
	{
		try
		{
			GeneralCommandLine commandLine = createCommandLine(settings).withCharset(StandardCharsets.UTF_8);
			options.forEach(commandLine::addParameter);
			return commandLine;
		}
		catch (InvalidPathException e)
		{
			throw new ExecutionException(e.getMessage(), e);
		}
	}

	private static @NotNull Path getLibraries(@NotNull Configuration settings) throws ExecutionException
	{
		Path folder;
		if (settings._javaRuntime.isBlank())
		{
			IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(PluginId.getId(PLUGIN_ID));
			if (plugin == null)
			{
				throw new ExecutionException("Unknown plugin " + PLUGIN_ID);
			}
			folder = plugin.getPluginPath()
						   .resolve("runtime");
		}
		else
		{
			folder = Path.of(settings._javaRuntime.trim());
			if (Files.isDirectory(folder.resolve("lib")))
			{
				// The structure of "installDist"
				folder = folder.resolve("lib");
			}
		}
		if (!Files.isDirectory(folder))
		{
			throw new ExecutionException(ScXmlSdkBundle.message("run.error.javaRuntime", folder));
		}
		return folder;
	}

	/**
	 * Searches a program in the path and in the folder used by Cargo, which is not always part of the path.
	 */
	private static @Nullable Path findCargoProgram(@NotNull String name)
	{
		String fileName = SystemInfo.isWindows ? name + ".exe" : name;
		File file = PathEnvironmentVariableUtil.findInPath(fileName);
		if (file != null)
		{
			return file.toPath();
		}
		Path program = Path.of(SystemProperties.getUserHome(), ".cargo", "bin", fileName);
		return Files.isRegularFile(program) ? program : null;
	}
}
