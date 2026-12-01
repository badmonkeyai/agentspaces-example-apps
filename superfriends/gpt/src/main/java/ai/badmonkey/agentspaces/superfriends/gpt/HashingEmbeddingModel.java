package ai.badmonkey.agentspaces.superfriends.gpt;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A deterministic bag-of-words embedding for level 0: each token (lower-cased, lightly stemmed)
 * hashes to one of {@code dimensions} buckets with a hashed sign, and the vector is L2
 * normalised. Two texts that share words rank close; nothing else is promised. The same text
 * embeds the same way on every run, which is what a test needs.
 */
public final class HashingEmbeddingModel implements EmbeddingModel {

    private final int dimensions;

    public HashingEmbeddingModel(int dimensions) {
        this.dimensions = dimensions;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> out = new ArrayList<>();
        int i = 0;
        for (String text : request.getInstructions()) {
            out.add(new Embedding(embed(text), i++));
        }
        return new EmbeddingResponse(out);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText() == null ? "" : document.getText());
    }

    @Override
    public float[] embed(String text) {
        float[] v = new float[dimensions];
        for (String token : (text == null ? "" : text).toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (token.isBlank()) {
                continue;
            }
            String stem = token.length() > 3 && token.endsWith("s") ? token.substring(0, token.length() - 1) : token;
            int h = stem.hashCode();
            int bucket = Math.floorMod(h, dimensions);
            v[bucket] += (h >>> 31) == 0 ? 1f : -1f;
        }
        double norm = 0;
        for (float f : v) {
            norm += f * f;
        }
        if (norm > 0) {
            float scale = (float) (1 / Math.sqrt(norm));
            for (int k = 0; k < v.length; k++) {
                v[k] *= scale;
            }
        }
        return v;
    }

    @Override
    public int dimensions() {
        return dimensions;
    }
}
