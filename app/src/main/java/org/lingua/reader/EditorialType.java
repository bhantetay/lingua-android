package org.lingua.reader;

import android.content.Context;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;

/** Shared, cached type system; preserve platform fallback for other scripts. */
final class EditorialType {
    private final Context context;
    private final Map<String,Typeface> cache = new HashMap<>();
    EditorialType(Context context){this.context=context.getApplicationContext();}
    static boolean hasThai(CharSequence s){if(s==null)return false;for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c>=0x0e01&&c<=0x0e5b)return true;}return false;}
    static boolean latinLanguage(String code){return "en".equals(code)||"pi".equals(code)||"fr".equals(code)||"de".equals(code)||"es".equals(code)||"it".equals(code)||"pt".equals(code)||"nl".equals(code)||"id".equals(code)||"ms".equals(code)||"vi".equals(code)||"ru".equals(code)||"el".equals(code);}
    Typeface face(String asset,int weight){String key=asset+":"+weight;Typeface old=cache.get(key);if(old!=null)return old;Typeface result;
        try {result=new Typeface.Builder(context.getAssets(),"type/"+asset+".ttf").setFontVariationSettings("'wght' "+weight).setWeight(weight).setFallback("sans-serif").build();}catch(RuntimeException ex){result=null;}
        if(result==null)result=Typeface.create(asset.contains("serif")?"serif":weight>=500?"sans-serif-medium":"sans-serif",Typeface.NORMAL);
        cache.put(key,result);return result;
    }
    Typeface ui(CharSequence s,boolean emphasized){return face(hasThai(s)?"thai_looped":"latin_sans",emphasized?500:400);}
    Typeface defaultReader(String language){if("th".equals(language))return face("thai_looped",400);if(latinLanguage(language))return face("latin_sans",400);return Typeface.DEFAULT;}
    Typeface choice(String label,String language){switch(label){
        case "Editorial":return defaultReader(language);
        case "Noto Sans Thai Looped":return face("thai_looped",400);
        case "Noto Serif Thai":return face("thai_serif",400);
        case "Noto Sans Thai":return face("thai_modern",400);
        case "Noto Sans":return face("latin_sans",400);
        case "Noto Serif":return face("latin_serif",400);
        default:return null;
    }}
}
