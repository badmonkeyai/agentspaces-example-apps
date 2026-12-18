/*
 * Copyright 2026 Bad Monkey, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ai.badmonkey.agentspaces.examples.modeldesk.peers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The desk's JVMs as child processes, for the demo and the fleet test: each starts from its module's classes and
 * {@code target/classpath.txt}, prints a JSON ready line, and answers commands on its stdin (the control line). Every line
 * a JVM prints is kept with the time it arrived, so a measurement can start or end on one.
 */
public final class Jvms implements AutoCloseable {

    /** A line a child JVM printed, and when it arrived ({@link System#nanoTime()}). */
    public record Line(String peer, String text, long nanos) {
    }

    private final Path root = resolveRoot();
    private final List<Process> processes = new ArrayList<>();
    private final List<Line> lines = new CopyOnWriteArrayList<>();
    private final String prefix;
    private final Path logs;

    /** @param echo whether to print each JVM line, prefixed with its peer, as it arrives */
    public Jvms(boolean echo) {
        this(echo, null);
    }

    /**
     * @param echo whether to print each JVM line, prefixed with its peer, as it arrives
     * @param logs a directory each JVM's output is also written to, as {@code <peer>.log}, or null
     */
    public Jvms(boolean echo, Path logs) {
        this.prefix = echo ? "" : null;
        this.logs = logs;
    }

    /** The model desk's root directory. */
    public Path root() {
        return root;
    }

    /** The model desk's root: the directory with spring-desk and micronaut-desk. */
    public static Path resolveRoot() {
        String basedir = System.getProperty("basedir");
        Path cursor = (basedir != null && !basedir.isBlank() ? Path.of(basedir) : Path.of("")).toAbsolutePath();
        while (cursor != null) {
            if (Files.exists(cursor.resolve("spring-desk/pom.xml")) && Files.exists(cursor.resolve("micronaut-desk/pom.xml"))) {
                return cursor;
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("could not locate model-desk root from " + Path.of("").toAbsolutePath());
    }

    /** Every line the JVMs printed so far. */
    public List<Line> lines() {
        return lines;
    }

    /** Starts one JVM and waits for the ready line naming {@code peer}. */
    public Process start(String module, String main, String peer, List<String> jvmArgs, List<String> args)
            throws IOException, InterruptedException {
        Path dir = root.resolve(module);
        String classpath = dir.resolve("target/classes") + java.io.File.pathSeparator
                + Files.readString(dir.resolve("target/classpath.txt")).trim();
        List<String> command = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Xmx512m"));
        command.addAll(jvmArgs);
        command.addAll(List.of("-cp", classpath, main));
        command.addAll(args);
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        processes.add(process);
        CountDownLatch ready = new CountDownLatch(1);
        java.io.Writer log = null;
        if (logs != null) {
            Files.createDirectories(logs);
            log = Files.newBufferedWriter(logs.resolve(peer + ".log"), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        }
        java.io.Writer logFile = log;
        Thread.ofVirtual().name(peer).start(() -> {
            try (BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = out.readLine()) != null) {
                    if (logFile != null) {
                        logFile.write(line + System.lineSeparator());
                        logFile.flush();
                    }
                    if (prefix != null) {
                        System.out.println("  [" + peer + "] " + line);
                    }
                    lines.add(new Line(peer, line, System.nanoTime()));
                    if (line.contains("\"ready\":true") && line.contains("\"peer\":\"" + peer + "\"")) {
                        ready.countDown();
                    }
                }
            } catch (IOException e) {
                // the process ended
            } finally {
                if (logFile != null) {
                    try {
                        logFile.close();
                    } catch (IOException e) {
                        // nothing to do
                    }
                }
            }
        });
        long started = System.nanoTime();
        while (!ready.await(250, TimeUnit.MILLISECONDS)) {
            if (!process.isAlive()) {
                throw new IllegalStateException(peer + " exited with code " + process.exitValue() + " before ready");
            }
            if (System.nanoTime() - started > Duration.ofSeconds(120).toNanos()) {
                throw new IllegalStateException(peer + " did not become ready within 120s");
            }
        }
        if (prefix != null) {
            System.out.println("  [jvms] " + peer + " ready in " + Duration.ofNanos(System.nanoTime() - started).toMillis()
                    + " ms");
        }
        return process;
    }

    /** A JVM's control line. */
    public static Writer control(Process process) {
        return new java.io.OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
    }

    /** Sends one command on a control line. */
    public static void command(Writer control, String command) throws IOException {
        control.write(command + "\n");
        control.flush();
    }

    /** Waits for {@code peer} to print a line containing {@code text}; returns it. */
    public Line awaitLine(String peer, String text) throws InterruptedException {
        return awaitLine(peer, text, Duration.ofSeconds(30));
    }

    /** Waits for {@code peer} to print a line containing {@code text}; returns it. */
    public Line awaitLine(String peer, String text, Duration within) throws InterruptedException {
        Peers.await(() -> lines.stream().anyMatch(l -> l.peer().equals(peer) && l.text().contains(text)), within,
                peer + " to say " + text);
        return lines.stream().filter(l -> l.peer().equals(peer) && l.text().contains(text)).findFirst().orElseThrow();
    }

    /**
     * Asks a JVM's control line for its rule versions until they contain {@code expected}: each answer is read as soon as
     * it comes, and an older version asks again at once, so the time this takes is the time the book takes to arrive.
     */
    public void awaitRules(Writer control, String peer, String expected) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        while (System.nanoTime() < deadline) {
            int seen = lines.size();
            command(control, "rules");
            long asked = System.nanoTime();
            Line answer = null;
            while (answer == null && System.nanoTime() - asked < Duration.ofSeconds(5).toNanos()) {
                answer = lines.subList(seen, lines.size()).stream()
                        .filter(l -> l.peer().equals(peer) && l.text().contains("\"versions\"")).findFirst().orElse(null);
                if (answer == null) {
                    Thread.sleep(10);
                }
            }
            if (answer != null && answer.text().contains(expected)) {
                return;
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException(peer + " never held " + expected);
    }

    /** A field of the ready line naming {@code peer}. */
    public String readyField(String peer, String field) {
        String line = lines.stream().map(Line::text)
                .filter(t -> t.contains("\"peer\":\"" + peer + "\"") && t.contains("\"" + field + "\""))
                .findFirst().orElseThrow(() -> new IllegalStateException("no " + field + " for " + peer));
        Matcher m = Pattern.compile("\"" + field + "\":\"([^\"]+)\"").matcher(line);
        if (!m.find()) {
            throw new IllegalStateException("no " + field + " in " + line);
        }
        return m.group(1);
    }

    @Override
    public void close() throws InterruptedException {
        for (Process p : processes) {
            p.destroy();
        }
        for (Process p : processes) {
            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
        }
        processes.clear();
    }
}
