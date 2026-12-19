package org.lingua.reader;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Only the chosen search terms leave Lingua. */
final class ImageSearch {
    static String google(String query) {
        String words=query.trim();
        if(words.isEmpty()||words.length()>180)throw new IllegalArgumentException();
        try{
            return "https://www.google.com/search?udm=2&q="+URLEncoder.encode(words,"UTF-8");
        }catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}
    }
}
