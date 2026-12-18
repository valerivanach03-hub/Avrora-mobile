package com.avrora.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Shared Avrora confirmation; show only validated destination information. */
final class ExternalLinkDialog {
    private final Activity activity;
    private final int bg, panel, fg, muted, accent, line;
    private ExternalLinkDialog(Activity a,boolean amoled){
        activity=a;bg=amoled?Color.BLACK:0xff0e131b;panel=amoled?0xff101719:0xff14212b;
        fg=amoled?0xffdce5e8:0xfff1f5f6;muted=0xffa0b5bf;accent=amoled?0xff4dbab9:0xff55d6d5;line=0xff293c48;
    }
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(activity);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void add(LinearLayout parent,View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);parent.addView(v,p);
    }
    private Button action(String label,boolean primary,Dialog dialog,Runnable run){
        Button b=new Button(activity);b.setText(label);b.setAllCaps(false);b.setTextSize(15);
        b.setTextColor(primary?0xff081819:fg);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2255d6d5),
            shape(primary?accent:panel,14,primary?0:line),null));
        b.setFilterTouchesWhenObscured(true);
        b.setOnTouchListener((v,event)->(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0||
            (android.os.Build.VERSION.SDK_INT>=29&&(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)!=0));
        b.setOnClickListener(v->{dialog.dismiss();if(!activity.isFinishing()&&!activity.isDestroyed()&&run!=null)run.run();});
        return b;
    }
    static Dialog blocked(Activity a,boolean amoled,String host){
        return blocked(a,amoled,host,"Возможная подмена домена","Адрес содержит признаки имитации известного сервиса. Avrora остановила переход. Откройте нужный сервис по знакомому адресу.");
    }
    static Dialog blocked(Activity a,boolean amoled,String host,String reason,String explanation){
        ExternalLinkDialog ui=new ExternalLinkDialog(a,amoled);
        Dialog dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(20),ui.dp(20),ui.dp(20),ui.dp(18));body.setBackground(ui.shape(ui.bg,24,ui.line));
        int warning=0xffe4a353;
        ui.add(body,ui.text("AVRORA  /  SHIELD",11,warning,true),0);
        ui.add(body,ui.text("Переход заблокирован",23,ui.fg,true),12);
        ui.add(body,ui.text(reason,15,warning,true),8);
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(ui.dp(14),ui.dp(12),ui.dp(14),ui.dp(12));card.setBackground(ui.shape(ui.panel,16,ui.line));
        ui.add(card,ui.text("Домен назначения (ASCII)",12,ui.muted,false),0);
        TextView domain=ui.text(host.isEmpty()?"Не удалось однозначно определить домен":host,14,ui.fg,false);
        domain.setTextDirection(View.TEXT_DIRECTION_LTR);ui.add(card,domain,8);ui.add(body,card,14);
        ui.add(body,ui.text(explanation,14,ui.muted,false),14);
        ui.add(body,ui.action("Остаться на странице",true,dialog,null),18);
        ScrollView sc=new ScrollView(a);sc.addView(body);dialog.setContentView(sc);dialog.setCanceledOnTouchOutside(false);
        Window window=dialog.getWindow();
        if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams p=window.getAttributes();p.dimAmount=.72f;window.setAttributes(p);}
        dialog.setOnShowListener(d->{Window w=dialog.getWindow();if(w!=null)w.setLayout(Math.min(ui.dp(420),a.getResources().getDisplayMetrics().widthPixels-ui.dp(32)),-2);});
        return dialog;
    }
    static Dialog create(Activity a,boolean amoled,boolean privateMode,String name,String url,String detail,
                         Runnable open,Runnable website){
        ExternalLinkDialog ui=new ExternalLinkDialog(a,amoled);
        Dialog dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(20),ui.dp(18),ui.dp(20),ui.dp(18));body.setBackground(ui.shape(ui.bg,24,ui.line));
        TextView eyebrow=ui.text("AVRORA  /  ВНЕШНИЙ ПЕРЕХОД",11,ui.accent,true);ui.add(body,eyebrow,0);
        ui.add(body,ui.text("Открыть "+name+"?",21,ui.fg,true),10);
        LinearLayout dest=new LinearLayout(a);dest.setOrientation(LinearLayout.VERTICAL);
        dest.setPadding(ui.dp(14),ui.dp(12),ui.dp(14),ui.dp(12));dest.setBackground(ui.shape(ui.panel,16,ui.line));
        ui.add(dest,ui.text("Адрес назначения",12,ui.muted,false),0);
        TextView target=ui.text(url,14,ui.fg,false);target.setTextIsSelectable(true);ui.add(dest,target,6);
        if(detail!=null&&!detail.isEmpty())ui.add(dest,ui.text(detail,12,ui.muted,false),8);
        ui.add(body,dest,14);
        ui.add(body,ui.text(privateMode?"Внешнее приложение находится вне приватного режима. При выходе из Avrora приватное окно закрывается.":"Вы покинете браузер. Проверяйте адрес и доверяйте только знакомым приложениям.",13,ui.muted,false),12);
        ui.add(body,ui.action("Открыть",true,dialog,open),16);
        ui.add(body,ui.action("На сайте",false,dialog,website),8);
        ui.add(body,ui.action("Отмена",false,dialog,null),8);
        ScrollView sc=new ScrollView(a);sc.setFillViewport(false);sc.addView(body);dialog.setContentView(sc);
        dialog.setCanceledOnTouchOutside(false);
        Window window=dialog.getWindow();
        if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams p=window.getAttributes();p.dimAmount=.72f;window.setAttributes(p);}
        dialog.setOnShowListener(d->{Window w=dialog.getWindow();if(w!=null)w.setLayout(Math.min(ui.dp(420),a.getResources().getDisplayMetrics().widthPixels-ui.dp(32)),-2);});
        return dialog;
    }
}
