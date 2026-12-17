package org.lingua.reader;

import java.net.URI;

/** Reading order for the optional sections of a single research proposal. */
final class ReviewFields {
    private ReviewFields() {}
    static final String[][] SENSE_GROUPS={
        {"Usage & grammar","usage","grammar","equivalence","breakdown","literalMeaning"},
        {"Word family & contrasts","family","distinction","antonyms"}
    };
    static final String[][] EXAMPLES={
        {"example","exampleReading","exampleTranslation","exampleSource"},
        {"example2","reading2","translation2","source2"},
        {"example3","reading3","translation3","source3"}
    };
    static final String[][] WORD_GROUPS={
        {"Origin & regional usage","etymology","region","regionalUsage","centralThai"},
        {"Sources","references","originSource"}
    };

    // Only compact standalone web addresses. Keep free-form citations intact.
    static String sourceHost(String value){
        try{
            URI uri=URI.create(value);
            if("https".equalsIgnoreCase(uri.getScheme())&&uri.getUserInfo()==null&&uri.getHost()!=null)
                return uri.getHost();
        }catch(IllegalArgumentException ignored){}
        return "";
    }
}
