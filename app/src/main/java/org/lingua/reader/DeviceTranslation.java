package org.lingua.reader;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Worker threads only. No cloud fallback or API credentials. */
final class DeviceTranslation {
    private DeviceTranslation() {}

    /** Only checks local language metadata. No model is requested. */
    static boolean available(String source,String target) {
        String from=TranslateLanguage.fromLanguageTag(TranslationPolicy.modelLanguage(source));
        String to=TranslateLanguage.fromLanguageTag(TranslationPolicy.modelLanguage(target));
        return from!=null && to!=null && !from.equals(to);
    }

    static String translate(String source, String target, String text) throws IOException, InterruptedException {
        String from = TranslateLanguage.fromLanguageTag(TranslationPolicy.modelLanguage(source));
        String to = TranslateLanguage.fromLanguageTag(TranslationPolicy.modelLanguage(target));
        if (from == null || to == null)
            throw new IOException("Google ML Kit doesn’t support this language pair. Choose another translator.");
        if (from.equals(to)) throw new IOException("Choose a different target language.");
        if (Thread.interrupted()) throw new InterruptedException();
        Translator client = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(from).setTargetLanguage(to).build());
        boolean loaded = false;
        try {
            Tasks.await(client.downloadModelIfNeeded(), 180, TimeUnit.SECONDS);
            loaded = true;
            String result = Tasks.await(client.translate(text), 60, TimeUnit.SECONDS).trim();
            if (result.isEmpty()) throw new IOException("No translation returned. Try a shorter selection.");
            return result;
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException(loaded ? "On-device translation failed. Try a shorter selection."
                    : "Couldn’t prepare the language pack. Check your connection and free storage, then retry.", e);
        } finally {
            client.close();
        }
    }
}
