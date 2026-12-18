package com.avrora.mobile;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.speech.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

final class VoicePanel {
    static final int PERMISSION_REQUEST=707;
    private final MainActivity a;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Dialog dialog;
    private SpeechRecognizer recognizer;
    private TextView status,transcript,hint;
    private MicView mic;
    private Button retry;
    private boolean listening,waitingPermission,permissionReady;
    private int generation;
    private final Runnable timeout=()->fail("Речь не распознана. Попробуйте ещё раз.");
    VoicePanel(MainActivity activity){a=activity;}
    private GradientDrawable shape(int color,int radius,int border){GradientDrawable d=a.rounded(color,radius);if(border!=0)d.setStroke(a.dp(1),border);return d;}
    void open(){
        if(dialog!=null&&dialog.isShowing())return;
        if(a.stopped||a.destroying||a.isFinishing()||a.isDestroyed())return;
        ((InputMethodManager)a.getSystemService(MainActivity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(a.address.getWindowToken(),0);
        Dialog d=new Dialog(a);dialog=d;
        LinearLayout l=new LinearLayout(a);l.setOrientation(1);l.setGravity(Gravity.CENTER_HORIZONTAL);l.setPadding(a.dp(22),a.dp(20),a.dp(22),a.dp(16));
        int surface=a.amoled()?0xf2060a0c:0xf214212b;
        l.setBackground(shape(surface,28,0x8055d6d5));
        TextView brand=a.label("A V R O R A  ·  V O I C E",11,a.teal);brand.setGravity(Gravity.CENTER);l.addView(brand);
        mic=new MicView();LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(a.dp(132),a.dp(132));mlp.topMargin=a.dp(12);l.addView(mic,mlp);
        mic.setContentDescription("Остановить прослушивание");mic.setOnClickListener(v->{if(listening&&recognizer!=null){try{recognizer.stopListening();listening=false;mic.setListening(false);status.setText("Распознаём речь…");}catch(RuntimeException ex){fail("Не удалось распознать речь.");}}else if(!waitingPermission)start();});
        status=a.label("Что найти?",23,a.fg);status.setGravity(Gravity.CENTER);l.addView(status,new LinearLayout.LayoutParams(-1,-2));
        transcript=a.label("",17,a.teal);transcript.setGravity(Gravity.CENTER);transcript.setMaxLines(4);transcript.setEllipsize(android.text.TextUtils.TruncateAt.END);transcript.setPadding(0,a.dp(10),0,a.dp(6));l.addView(transcript,new LinearLayout.LayoutParams(-1,-2));
        hint=a.label("Произнесите поисковый запрос",13,a.muted);hint.setGravity(Gravity.CENTER);hint.setPadding(0,0,0,a.dp(12));l.addView(hint,new LinearLayout.LayoutParams(-1,-2));
        TextView privacy=a.label("Речь распознаёт служба Android. Может потребоваться интернет.",11,a.muted);privacy.setGravity(Gravity.CENTER);privacy.setPadding(0,0,0,a.dp(10));l.addView(privacy,new LinearLayout.LayoutParams(-1,-2));
        retry=a.button("Повторить",()->start());retry.setTextSize(15);retry.setVisibility(View.GONE);LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,a.dp(44));rlp.bottomMargin=a.dp(6);l.addView(retry,rlp);
        Button cancel=a.button("Отмена",()->close());cancel.setTextSize(15);cancel.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3355d6d5),shape(a.amoled()?0x30101c20:0x301b3036,14,a.amoled()?0x60303e42:0x60455c64),null));l.addView(cancel,new LinearLayout.LayoutParams(-1,a.dp(44)));
        d.setContentView(l);d.setCanceledOnTouchOutside(true);
        d.setOnDismissListener(x->{if(dialog==d){dialog=null;waitingPermission=false;permissionReady=false;release();}});
        d.show();Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.40f);int width=Math.min(a.dp(380),a.getResources().getDisplayMetrics().widthPixels-a.dp(32));w.setLayout(width,-2);w.setGravity(Gravity.CENTER);}
        start();
    }
    boolean visible(){return dialog!=null&&dialog.isShowing()&&!a.stopped&&!a.destroying&&!a.isFinishing()&&!a.isDestroyed();}
    void start(){
        if(!visible()||waitingPermission)return;
        release();retry.setVisibility(View.GONE);transcript.setText("");status.setText("Что найти?");hint.setText("Произнесите поисковый запрос");
        if(a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            waitingPermission=true;status.setText("Доступ к микрофону");hint.setText("Разрешите запись звука для голосового поиска");
            try{a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},PERMISSION_REQUEST);}catch(RuntimeException ex){waitingPermission=false;fail("Не удалось запросить доступ к микрофону.");}return;
        }
        try{
            if(!SpeechRecognizer.isRecognitionAvailable(a)){fail("Служба распознавания речи недоступна.");return;}
            recognizer=SpeechRecognizer.createSpeechRecognizer(a);final int id=++generation;
            recognizer.setRecognitionListener(new RecognitionListener(){
                boolean valid(){return id==generation&&visible();}
                @Override public void onReadyForSpeech(Bundle p){if(valid()){status.setText("Что найти?");hint.setText("Слушаю…");mic.setListening(true);}}
                @Override public void onBeginningOfSpeech(){if(valid()){status.setText("Слушаю…");mic.setListening(true);}}
                @Override public void onRmsChanged(float rms){if(valid()&&listening)mic.level(rms);}
                @Override public void onBufferReceived(byte[] buffer){}
                @Override public void onEndOfSpeech(){if(valid()){listening=false;mic.setListening(false);status.setText("Распознаём речь…");hint.setText("Обработка запроса");}}
                @Override public void onError(int error){if(valid())fail(errorText(error));}
                @Override public void onResults(Bundle b){if(!valid())return;String text=first(b);if(text.isEmpty()){fail("Не удалось распознать речь.");return;}close();a.submitVoiceQuery(text);}
                @Override public void onPartialResults(Bundle b){if(valid()){String text=first(b);if(!text.isEmpty())transcript.setText(text);}}
                @Override public void onEvent(int type,Bundle b){}
            });
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag());i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
            listening=true;status.setText("Подключаем микрофон…");mic.setListening(true);handler.postDelayed(timeout,25000);recognizer.startListening(i);
        }catch(RuntimeException ex){fail("Не удалось запустить распознавание речи.");}
    }
    String first(Bundle b){if(b==null)return "";ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);return r==null||r.isEmpty()||r.get(0)==null?"":r.get(0).trim();}
    String errorText(int e){switch(e){
        case SpeechRecognizer.ERROR_AUDIO:return "Не удалось получить звук с микрофона.";
        case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:return "Нет доступа к микрофону.";
        case SpeechRecognizer.ERROR_NETWORK:case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:return "Нет соединения со службой распознавания.";
        case SpeechRecognizer.ERROR_NO_MATCH:case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:return "Не расслышал запрос. Попробуйте ещё раз.";
        case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:return "Микрофон занят. Попробуйте ещё раз.";
        default:return "Служба распознавания временно недоступна.";
    }}
    void fail(String text){release();if(!visible())return;status.setText("Попробуйте ещё раз");hint.setText(text);retry.setVisibility(View.VISIBLE);mic.setContentDescription("Повторить голосовой поиск");}
    void permissionResult(int[] results){
        if(!waitingPermission)return;
        waitingPermission=false;
        if(dialog==null||!dialog.isShowing()||a.destroying||a.isFinishing()||a.isDestroyed())return;
        if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED){
            if(visible())start();else permissionReady=true;
        }else if(visible())fail("Разрешите микрофон в настройках Android.");else close();
    }
    void onResume(){if(permissionReady){permissionReady=false;if(visible())start();}}
    void release(){generation++;handler.removeCallbacks(timeout);listening=false;if(mic!=null)mic.setListening(false);SpeechRecognizer old=recognizer;recognizer=null;if(old!=null){try{old.cancel();}catch(RuntimeException ignored){}try{old.destroy();}catch(RuntimeException ignored){}}}
    void close(){waitingPermission=false;permissionReady=false;release();Dialog d=dialog;dialog=null;if(d!=null)d.dismiss();}
    void onStop(){release();if(!waitingPermission)close();}
    final class MicView extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);float level;boolean live;long begin;
        MicView(){super(a);setFocusable(true);}
        void setListening(boolean on){live=on;level=0;begin=SystemClock.uptimeMillis();invalidate();}
        void level(float rms){level=Math.min(1,Math.max(0,(rms+2)/12));invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float cx=getWidth()/2f,cy=getHeight()/2f,s=Math.min(cx,cy)/66f;c.save();c.translate(cx,cy);c.scale(s,s);
            float pulse=live?(float)((Math.sin((SystemClock.uptimeMillis()-begin)/300.0)+1)*.5):0;
            paint.setStyle(Paint.Style.FILL);paint.setColor(0x1855d6d5);c.drawCircle(0,0,51+6*pulse+4*level,paint);
            paint.setColor(0x3055d6d5);c.drawCircle(0,0,43+4*pulse+4*level,paint);
            paint.setColor(a.amoled()?0xff0c2325:0xff123334);c.drawCircle(0,0,36,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.3f);paint.setColor(0x9955d6d5);c.drawCircle(0,0,36,paint);
            paint.setColor(a.teal);paint.setStrokeWidth(2.6f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            Path p=new Path();p.addRoundRect(-6,-19,6,5,6,6,Path.Direction.CW);p.moveTo(-12,-1);p.cubicTo(-12,14,12,14,12,-1);p.moveTo(0,10);p.lineTo(0,19);p.moveTo(-7,19);p.lineTo(7,19);c.drawPath(p,paint);c.restore();
            if(live)postInvalidateDelayed(40);
        }
    }
}
