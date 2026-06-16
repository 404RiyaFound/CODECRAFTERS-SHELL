import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {

        Scanner scanner = new Scanner(System.in);
        String currentDir = System.getProperty("user.dir");

        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();

            String[] words = parse(input);
            if (words.length == 0) {
                continue;
            }

            int redirectIndex = -1;

            for (int i = 0; i < words.length; i++) {
                if (words[i].equals(">")
                        || words[i].equals("1>")
                        || words[i].equals("2>")
                        || words[i].equals(">>")
                        || words[i].equals("1>>")
                        || words[i].equals("2>>")) {
                    redirectIndex = i;
                    break;
                }
            }

            String stdoutFile = null;
            String stderrFile = null;
            boolean appendStdout = false;
            boolean appendStderr = false;
            String[] cmdWords = words;

            if (redirectIndex != -1) {
                if (redirectIndex + 1 < words.length) {
                    String op = words[redirectIndex];

                    if (op.equals("2>") || op.equals("2>>")) {
                        stderrFile = words[redirectIndex + 1];

                        if (op.equals("2>>")) {
                            appendStderr = true;
                        }
                    } else {
                        stdoutFile = words[redirectIndex + 1];

                        if (op.equals(">>") || op.equals("1>>")) {
                            appendStdout = true;
                        }
                    }
                }

                cmdWords = Arrays.copyOfRange(words, 0, redirectIndex);
            }

            if (cmdWords.length == 0) {
                continue;
            }

            String command = cmdWords[0];

            if (command.equals("exit")) {
                break;
            } else if (command.equals("echo")) {
                createEmptyFile(stderrFile);

                String output = String.join(" ", Arrays.copyOfRange(cmdWords, 1, cmdWords.length));

                if (stdoutFile != null) {
                    writeStdout(stdoutFile, output + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(output);
                }
            } else if (command.equals("type")) {
                createEmptyFile(stderrFile);

                String output = type(cmdWords[1]);

                if (stdoutFile != null) {
                    writeStdout(stdoutFile, output + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(output);
                }
            } else if (command.equals("pwd")) {
                createEmptyFile(stderrFile);

                if (stdoutFile != null) {
                    writeStdout(stdoutFile, currentDir + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(currentDir);
                }
            } else if (command.equals("cd")) {
                String dir = cmdWords[1];

                File target;

                if (dir.equals("~")) {
                    target = new File(System.getenv("HOME"));
                } else if (dir.startsWith("/")) {
                    target = new File(dir);
                } else {
                    target = new File(currentDir, dir);
                }

                target = target.getCanonicalFile();

                if (target.exists() && target.isDirectory()) {
                    currentDir = target.getAbsolutePath();
                } else {
                    String error = "cd: " + dir + ": No such file or directory";

                    if (stderrFile != null) {
                        Files.writeString(Path.of(stderrFile), error + System.lineSeparator());
                    } else {
                        System.out.println(error);
                    }
                }
            } else if (command.equals("jobs")) {
                // do nothing
            } else if (getExecutable(command) != null) {
                ProcessBuilder pb = new ProcessBuilder(cmdWords);
                pb.directory(new File(currentDir));

                if (stdoutFile != null) {
                    if (appendStdout) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(stdoutFile)));
                    } else {
                        pb.redirectOutput(new File(stdoutFile));
                    }
                }

                if (stderrFile != null) {
                    if (appendStderr) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(new File(stderrFile)));
                    } else {
                        pb.redirectError(new File(stderrFile));
                    }
                } else {
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                }

                Process process = pb.start();

                if (stdoutFile == null) {
                    process.getInputStream().transferTo(System.out);
                }

                process.waitFor();
            } else {
                System.out.println(input + ": command not found");
            }
        }

        scanner.close();
    }

    public static String type(String command) {
        String[] builtins = {"exit", "echo", "type", "pwd", "cd", "jobs"};

        for (String builtin : builtins) {
            if (builtin.equals(command)) {
                return command + " is a shell builtin";
            }
        }

        String[] paths = System.getenv("PATH").split(File.pathSeparator);

        for (String path : paths) {
            File file = new File(path, command);

            if (file.exists() && file.canExecute()) {
                return command + " is " + file.getAbsolutePath();
            }
        }

        return command + ": not found";
    }

    public static String getExecutable(String command) {
        String[] paths = System.getenv("PATH").split(File.pathSeparator);

        for (String path : paths) {
            File file = new File(path, command);

            if (file.exists() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }

        return null;
    }

    private static void createEmptyFile(String file) throws Exception {
        if (file != null) {
            Files.writeString(Path.of(file), "");
        }
    }

    private static void writeStdout(String file, String content, boolean append) throws Exception {
        if (append) {
            Files.writeString(
                    Path.of(file),
                    content,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } else {
            Files.writeString(Path.of(file), content);
        }
    }

    private static String[] parse(String input) {
        java.util.List<String> args = new java.util.ArrayList<>();

        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escaped = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (escaped) {
                current.append(c);
                escaped = false;
            } else if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '\\' && i + 1 < input.length()) {
                    char next = input.charAt(i + 1);

                    if (next == '"' || next == '\\') {
                        current.append(next);
                        i++;
                    } else {
                        current.append('\\');
                    }
                } else if (c == '"') {
                    inDoubleQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '\'') {
                inSingleQuotes = true;
            } else if (c == '"') {
                inDoubleQuotes = true;
            } else if (c == ' ') {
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
}
