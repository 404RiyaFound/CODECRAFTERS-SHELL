import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        String currentDir = System.getProperty("user.dir");
        PrintStream originalOut = System.out;

        while (true) {
            System.out.print("$ ");

            if (!sc.hasNextLine()) {
                break;
            }

            String input = sc.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            if (input.equals("exit 0") || input.equals("exit")) {
                break;
            }

            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) {
                continue;
            }

            // Check for redirection operators (> or 1>)
            String redirectFile = null;
            int redirectIndex = -1;

            for (int i = 0; i < argsList.size(); i++) {
                String arg = argsList.get(i);
                if (arg.equals(">") || arg.equals("1>")) {
                    if (i + 1 < argsList.size()) {
                        redirectFile = argsList.get(i + 1);
                        redirectIndex = i;
                        break;
                    }
                }
            }

            // If redirection is present, slice out the operator and the filename
            if (redirectIndex != -1) {
                argsList.remove(redirectIndex + 1); // Remove file
                argsList.remove(redirectIndex); // Remove > or 1>
            }

            String command = argsList.get(0);

            // Set up redirection for Builtins if needed
            if (redirectFile != null
                    && (command.equals("echo")
                            || command.equals("pwd")
                            || command.equals("cd")
                            || command.equals("type"))) {
                File file = new File(redirectFile);
                if (file.getParentFile() != null) {
                    file.getParentFile().mkdirs();
                }
                PrintStream fileOut = new PrintStream(new FileOutputStream(file));
                System.setOut(fileOut);
            }

            try {
                if (command.equals("echo")) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i < argsList.size(); i++) {
                        sb.append(argsList.get(i));
                        if (i < argsList.size() - 1) {
                            sb.append(" ");
                        }
                    }
                    System.out.println(sb.toString());
                    continue;
                }

                if (command.equals("pwd")) {
                    System.out.println(currentDir);
                    continue;
                }

                if (command.equals("cd")) {
                    String targetPath = argsList.size() > 1 ? argsList.get(1) : "~";
                    File dir;

                    if (targetPath.equals("~")) {
                        String homeEnv = System.getenv("HOME");
                        if (homeEnv != null) {
                            dir = new File(homeEnv);
                        } else {
                            dir = new File(System.getProperty("user.home"));
                        }
                    } else if (targetPath.startsWith("/")) {
                        dir = new File(targetPath);
                    } else {
                        dir = new File(currentDir, targetPath);
                    }

                    if (dir.exists() && dir.isDirectory()) {
                        currentDir = dir.getCanonicalPath();
                    } else {
                        // Write error to standard error stream, not standard output
                        System.err.println("cd: " + targetPath + ": No such file or directory");
                    }
                    continue;
                }

                if (command.equals("type")) {
                    if (argsList.size() > 1) {
                        String targetCmd = argsList.get(1);
                        if (targetCmd.equals("echo")
                                || targetCmd.equals("exit")
                                || targetCmd.equals("type")
                                || targetCmd.equals("pwd")
                                || targetCmd.equals("cd")) {
                            System.out.println(targetCmd + " is a shell builtin");
                        } else {
                            String pathEnv = System.getenv("PATH");
                            boolean found = false;

                            if (pathEnv != null) {
                                String[] directories = pathEnv.split(File.pathSeparator);
                                for (String d : directories) {
                                    File file = new File(d, targetCmd);
                                    if (file.exists() && file.canExecute()) {
                                        System.out.println(
                                                targetCmd + " is " + file.getAbsolutePath());
                                        found = true;
                                        break;
                                    }
                                }
                            }

                            if (!found) {
                                System.out.println(targetCmd + ": not found");
                            }
                        }
                    }
                    continue;
                }

                // Handle External Programs
                String pathEnv = System.getenv("PATH");
                String fullPath = null;

                if (pathEnv != null) {
                    String[] directories = pathEnv.split(File.pathSeparator);
                    for (String d : directories) {
                        File file = new File(d, command);
                        if (file.exists() && file.canExecute()) {
                            fullPath = file.getAbsolutePath();
                            break;
                        }
                    }
                }

                if (fullPath != null) {
                    argsList.set(0, command);
                    ProcessBuilder pb = new ProcessBuilder(argsList);
                    pb.directory(new File(currentDir));
                    pb.environment().put("PATH", pathEnv);

                    if (redirectFile != null) {
                        File file = new File(redirectFile);
                        if (file.getParentFile() != null) {
                            file.getParentFile().mkdirs();
                        }
                        pb.redirectOutput(file);
                        pb.redirectError(
                                ProcessBuilder.Redirect.INHERIT); // Errors still go to console
                    } else {
                        pb.inheritIO();
                    }

                    Process process = pb.start();
                    process.waitFor();
                } else {
                    System.out.println(input + ": command not found");
                }
            } finally {
                // Always restore standard output after execution completes
                if (System.out != originalOut) {
                    System.out.close();
                    System.setOut(originalOut);
                }
            }
        }

        sc.close();
    }

    private static List<String> parseArguments(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder currentToken = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean complexToken = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\' && !inSingleQuotes) {
                if (inDoubleQuotes) {
                    if (i + 1 < input.length()) {
                        char nextChar = input.charAt(i + 1);
                        if (nextChar == '"'
                                || nextChar == '\\'
                                || nextChar == '$'
                                || nextChar == '`') {
                            currentToken.append(nextChar);
                            i++;
                        } else {
                            currentToken.append(c);
                        }
                        complexToken = true;
                    } else {
                        currentToken.append(c);
                    }
                } else {
                    if (i + 1 < input.length()) {
                        i++;
                        currentToken.append(input.charAt(i));
                        complexToken = true;
                    }
                }
            } else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                complexToken = true;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                complexToken = true;
            } else if (c == ' ' && !inSingleQuotes && !inDoubleQuotes) {
                if (currentToken.length() > 0 || complexToken) {
                    tokens.add(currentToken.toString());
                    currentToken.setLength(0);
                    complexToken = false;
                }
            } else {
                currentToken.append(c);
            }
        }

        if (currentToken.length() > 0 || complexToken) {
            tokens.add(currentToken.toString());
        }

        return tokens;
    }
}
