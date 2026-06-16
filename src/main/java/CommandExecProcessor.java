import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public record CommandExecProcessor(String command, String path) implements CommandProcessor {


    @Override
    public void process() {

        String[] commandParts = command.split(" ", 2);
        List<String> args = ArgumentsParser.parseShellArgumentsToArray(command);
        String commandName =  args.getFirst();
        args.removeFirst();

        List<String> arguments = new ArrayList<>();
        if (commandParts.length > 1) {
            String argsString = commandParts[1];
            arguments = ArgumentsParser.parseShellArgumentsToArray(argsString);
        }

        List<String> commandToRun = new ArrayList<>();
        commandToRun.add(commandName);
        commandToRun.addAll(args);

        DirContext dirContext = DirContextImpl.getInstance();
        String currentDir = dirContext.currentPath();

        ExecRunner execRunner = new ExecRunner();
        execRunner.run(currentDir, commandToRun);
    }


}