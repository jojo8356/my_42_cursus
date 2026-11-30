package fr._42.printer.app;

import com.beust.jcommander.Parameter;
import com.beust.jcommander.Parameters;

@Parameters(separators = "=")
public final class CLIOptions {
    @Parameter(names = "--white", description = "Background color for white pixels")
    public String white = "WHITE";

    @Parameter(names = "--black", description = "Background color for black pixels")
    public String black = "BLACK";

    @Parameter(names = "--help", help = true, description = "Show help")
    public boolean help;
}
