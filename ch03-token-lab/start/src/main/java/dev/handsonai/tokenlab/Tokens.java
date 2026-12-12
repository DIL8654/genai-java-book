package dev.handsonai.tokenlab;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingType;
import com.knuddels.jtokkit.api.IntArrayList;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits text into tokens the way an OpenAI-family tokenizer (o200k_base) does.
 * Other models split differently, so treat the result as an estimate, not as a bill.
 */
final class Tokens {

    private static final Encoding ENCODING =
            Encodings.newDefaultEncodingRegistry().getEncoding(EncodingType.O200K_BASE);

    private Tokens() {}

    /** The text of each token, in order. */
    static List<String> pieces(String text) {
        IntArrayList ids = ENCODING.encode(text);
        List<String> pieces = new ArrayList<>();
        // Decode one id at a time. A token that holds part of an emoji shows as a replacement character.
        for (int i = 0; i < ids.size(); i++) {
            IntArrayList one = new IntArrayList();
            one.add(ids.get(i));
            pieces.add(ENCODING.decode(one));
        }
        return pieces;
    }
}
