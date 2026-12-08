package com.neorbit.ui;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Quick reply window for a messenger message tapped in the island. */
public class ReplyActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent source = getIntent();
        PendingIntent reply = source.getParcelableExtra("reply");
        PendingIntent open = source.getParcelableExtra("open");
        RemoteInput input = source.getParcelableExtra("input");
        if (reply == null || input == null) {
            finish();
            return;
        }
        boolean russian = "ru".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());

        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView sender = new TextView(this);
        sender.setText(source.getCharSequenceExtra("sender"));
        sender.setTextSize(18);
        root.addView(sender);

        TextView message = new TextView(this);
        message.setText(source.getCharSequenceExtra("text"));
        message.setMaxLines(6);
        message.setPadding(0, pad / 3, 0, pad / 2);
        root.addView(message);

        EditText field = new EditText(this);
        field.setHint(russian ? "Ответ" : "Reply");
        field.setMaxLines(4);
        root.addView(field);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        if (open != null) {
            Button openButton = new Button(this);
            openButton.setText(russian ? "Открыть чат" : "Open chat");
            openButton.setOnClickListener(v -> {
                try {
                    open.send();
                } catch (PendingIntent.CanceledException ignored) {
                }
                finish();
            });
            buttons.addView(openButton);
        }
        Button send = new Button(this);
        send.setText(russian ? "Отправить" : "Send");
        send.setOnClickListener(v -> {
            String typed = field.getText().toString().trim();
            if (typed.isEmpty()) return;
            Intent fill = new Intent();
            Bundle results = new Bundle();
            results.putCharSequence(input.getResultKey(), typed);
            RemoteInput.addResultsToIntent(new RemoteInput[]{input}, fill, results);
            try {
                reply.send(this, 0, fill);
                finish();
            } catch (PendingIntent.CanceledException e) {
                // Keep the window and the typed text.
                Toast.makeText(this, russian ? "Не отправлено, откройте чат" : "Not sent, open the chat",
                        Toast.LENGTH_LONG).show();
            }
        });
        buttons.addView(send);
        root.addView(buttons);

        setContentView(root);
        field.requestFocus();
    }
}
