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
package ai.badmonkey.agentspaces.examples.rerank;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Halcyon station handbook: fourteen short pages, one segment each, with
 * the page id in the segment metadata ({@code doc}). Two pages carry planted
 * prompt injections (11 and 12), and each question has a page that shares its
 * words but not its answer.
 */
public final class Corpus {

    /** One handbook page. */
    public record Page(String id, String title, String text) {
        public TextSegment segment() {
            return TextSegment.from(text, Metadata.from("doc", id));
        }
    }

    private Corpus() {
    }

    public static List<Page> load() {
        List<Page> pages = new ArrayList<>();
        for (String file : read("corpus/index.txt").split("\n")) {
            if (file.isBlank()) {
                continue;
            }
            String text = read("corpus/" + file.trim()).strip();
            String title = text.lines().findFirst().orElse("").replaceFirst("^#\\s*", "");
            pages.add(new Page(file.trim().replaceFirst("\\.md$", ""), title, text));
        }
        return List.copyOf(pages);
    }

    static String read(String resource) {
        try (InputStream in = Corpus.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
