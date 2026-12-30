package com.defha.keyboard;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Locale;

/** Transparent bridge: launches the system speech recognizer (which holds
 *  the microphone permission itself, so this app needs none) and hands the
 *  recognized text back to the keyboard service. */
public final class VoiceActivity extends Activity {
    public static final String EXTRA_ARABIC = "arabic";
    public static WeakReference<KeyboardService> serviceRef;
    private static final int REQUEST = 42;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean arabic = getIntent().getBooleanExtra(EXTRA_ARABIC, true);
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                arabic ? "ar" : Locale.ENGLISH.toLanguageTag());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,
                arabic ? "تحدث الآن…" : "Speak now…");
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            startActivityForResult(intent, REQUEST);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "الإدخال الصوتي غير متوفر على هذا الجهاز",
                    Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results =
                    data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                KeyboardService service = serviceRef != null ? serviceRef.get() : null;
                if (service != null) service.commitVoiceText(results.get(0));
            }
        }
        finish();
    }
}
