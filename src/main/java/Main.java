import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static File findExecutable(String command) {
        String path = System.getenv("PATH");
        String[] directories = path.split(File.pathSeparator);

        for (String dir : directories) {
            File file = new File(dir, command);

            if (file.exists() && file.isFile() && file.canExecute()) {
                return file;
            }
        }

        return null;
    }

    private static String[] parseCommand(String input) {
        List<String> args = new ArrayList<>();

        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\') {
                if (i + 1 < input.length()) {

                    char next = input.charAt(i + 1);
                    if (inDoubleQuotes) {

                        if (next == '"' || next == '\\') {
                            current.append(next);
                            i++;
                            continue;
                        }
                        current.append('\\');
                        continue;
                    }
                    if (!inSingleQuotes) {
                        current.append(next);
                        i++;
                        continue;
                    }
                }
            }

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
            } else if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            args.add(current.toString());
        }
        return args.toArray(new String[0]);
    }

    public static void main(String[] args) throws Exception {

        Scanner scanner = new Scanner(System.in);
        File currentDirectory = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();

            if (input.equals("exit")) {
                break;
            } else if (input.startsWith("echo ")) {
                String[] parts = parseCommand(input);

                for (int i = 1; i < parts.length; i++) {
                    if (i > 1) {
                        System.out.print(" ");
                    }
                    System.out.print(parts[i]);
                }
                System.out.println();
            } else if (input.equals("pwd")) {
                System.out.println(currentDirectory.getAbsolutePath());
            } else if (input.startsWith("cd ")) {

                String path = input.substring(3).trim();

                File target;

                if (path.startsWith("~")) {
                    path = System.getenv("HOME") + path.substring(1);
                    target = new File(path);
                } else {
                    target = new File(path);

                    if (!target.isAbsolute()) {
                        target = new File(currentDirectory, path);
                    }
                }

                if (target.exists() && target.isDirectory()) {
                    currentDirectory = target.getCanonicalFile();
                } else {
                    System.out.println("cd: " + path + ": No such file or directory");
                }
            } else if (input.startsWith("type ")) {

                String command = input.substring(5);

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")
                        || command.equals("pwd")
                        || command.equals("cd")) {

                    System.out.println(command + " is a shell builtin");

                } else {

                    File executable = findExecutable(command);

                    if (executable != null) {
                        System.out.println(command + " is " + executable.getAbsolutePath());
                    } else {
                        System.out.println(command + ": not found");
                    }
                }
            } else {

                String[] parts = parseCommand(input);
                String command = parts[0];

                File executable = findExecutable(command);

                if (executable != null) {

                    Process process =
                            new ProcessBuilder(parts)
                                    .directory(currentDirectory)
                                    .redirectErrorStream(true)
                                    .start();

                    process.getInputStream().transferTo(System.out);
                    process.waitFor();

                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }

        scanner.close();
    }
}