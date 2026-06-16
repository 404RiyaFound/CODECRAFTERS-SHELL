public class CommandFactory {


    public CommandProcessor getCommand(String command) {


        if (command != null && command.contains("cd")) {
            return new CdCommandProcessor(command);
        }

        if (command != null && command.contains("type")) {
            return new TypeCommandProcessor(command);
        }
        if (command != null && command.contains("pwd")) {
            return new PwdCommandProcessor();
        }
        if (command != null && command.contains("exit")) {
            return new ExitCommandProcessor(command);
        }
        if (command != null && command.contains("echo")) {
            return new EchoCommandProcessor(command);
        }
        if (command != null) {
            String path = ArgumentsParser.parseShellArgumentsToArray(command).getFirst();
            path = CommandType.getPath(path);
            if (path != null) {
                return new CommandExecProcessor(command, path);
            }
        }


        switch (command) {
            default -> {
                return new DefaultCommandProcessor(command);
            }
        }
    }
}