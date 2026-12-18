package org.lingua.reader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Display only. Preserve sentence punctuation and keep short phrases together. */
final class NoteSections {
    private static final Pattern BREAK=Pattern.compile("\\r?\\n+|\\s+[•▪]\\s+|(?<=;)\\s+|(?<=[.!?])\\s+(?=[A-Z\\p{IsThai}])");
    static List<String> split(String text){
        List<String> parts=new ArrayList<>();
        for(String part:BREAK.split(text.trim(),16)){
            if(!part.trim().isEmpty())parts.add(part.trim());
        }
        return parts;
    }
}
