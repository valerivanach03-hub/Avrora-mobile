package com.avrora.mobile;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.Locale;

final class DownloadConfirm {
    private static GradientDrawable surface(MainActivity a,int color,int radius,int stroke){
        GradientDrawable d=a.rounded(color,radius);if(stroke!=0)d.setStroke(a.dp(1),stroke);return d;
    }
    private static void gap(MainActivity a,LinearLayout l,int n){l.addView(new View(a),new LinearLayout.LayoutParams(1,a.dp(n)));}
    private static String size(long n){
        if(n<=0)return "Уточняется при загрузке";
        if(n>=1073741824L)return String.format(Locale.getDefault(),"%.1f ГБ",n/1073741824.0);
        if(n>=1048576)return String.format(Locale.getDefault(),"%.1f МБ",n/1048576.0);
        if(n>=1024)return String.format(Locale.getDefault(),"%.0f КБ",n/1024.0);
        return n+" Б";
    }
    private static TextView center(MainActivity a,String text,int sp,int color){TextView t=a.label(text,sp,color);t.setGravity(Gravity.CENTER);return t;}
    private static void detail(MainActivity a,LinearLayout l,String key,String value){
        TextView caption=a.label(key,12,a.muted);l.addView(caption,new LinearLayout.LayoutParams(-1,-2));gap(a,l,3);
        TextView t=a.label(value,15,a.fg);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);l.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    static Dialog create(MainActivity a,String name,String host,long length,boolean temporary,int risk,Runnable accept){
        Dialog d=new Dialog(a);
        LinearLayout l=new LinearLayout(a);l.setOrientation(1);l.setGravity(Gravity.CENTER_HORIZONTAL);l.setPadding(a.dp(20),a.dp(20),a.dp(20),a.dp(16));
        l.setBackground(surface(a,a.amoled()?0xf2060a0c:0xf214212b,28,0x8055d6d5));
        l.addView(center(a,"A V R O R A  ·  D O W N L O A D",11,a.teal));gap(a,l,12);
        FrameLayout emblem=new FrameLayout(a);emblem.setBackground(surface(a,a.amoled()?0xff0c2325:0xff123334,30,0x8055d6d5));
        ImageView glyph=new ImageView(a);glyph.setImageDrawable(a.new Glyph("download"));emblem.addView(glyph,new FrameLayout.LayoutParams(a.dp(36),a.dp(36),Gravity.CENTER));l.addView(emblem,new LinearLayout.LayoutParams(a.dp(60),a.dp(60)));gap(a,l,12);
        TextView heading=center(a,risk>0?"Проверить загрузку":"Скачать файл?",22,a.fg);heading.setTypeface(Typeface.DEFAULT,Typeface.BOLD);l.addView(heading);gap(a,l,14);
        LinearLayout info=new LinearLayout(a);info.setOrientation(1);info.setPadding(a.dp(14),a.dp(12),a.dp(14),a.dp(12));info.setBackground(surface(a,a.bg,16,a.line));
        detail(a,info,"Название файла",name==null?"Файл":name);gap(a,info,10);
        detail(a,info,"Источник",host==null?"Неизвестен":host);gap(a,info,10);
        detail(a,info,"Размер",size(length));l.addView(info,new LinearLayout.LayoutParams(-1,-2));gap(a,l,12);
        TextView note=center(a,temporary?"Временный файл страницы · до 32 МБ":"Файл будет загружен системой Android",12,a.muted);l.addView(note,new LinearLayout.LayoutParams(-1,-2));gap(a,l,16);
        if(risk>0){TextView warning=a.label(DownloadSecurity.warning(risk),14,0xffe4a353);warning.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));warning.setBackground(surface(a,a.bg,14,0xffa87742));l.addView(warning,new LinearLayout.LayoutParams(-1,-2));gap(a,l,12);}
        Button yes=a.button(risk>0?"Скачать всё равно":"Скачать",()->{});yes.setTextSize(16);yes.setTextColor(0xff081819);yes.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000),surface(a,a.teal,14,0),null));
        yes.setFilterTouchesWhenObscured(true);
        yes.setOnTouchListener((v,event)->(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0||(android.os.Build.VERSION.SDK_INT>=29&&(event.getFlags()&MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)!=0));
        yes.setOnClickListener(view->{yes.setEnabled(false);try{accept.run();}finally{d.dismiss();}});l.addView(yes,new LinearLayout.LayoutParams(-1,a.dp(48)));gap(a,l,8);
        Button no=a.button("Отмена",d::dismiss);no.setTextSize(15);no.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3355d6d5),surface(a,a.amoled()?0x30101c20:0x301b3036,14,a.line),null));l.addView(no,new LinearLayout.LayoutParams(-1,a.dp(44)));
        ScrollView scroll=new ScrollView(a);scroll.addView(l,new ScrollView.LayoutParams(-1,-2));d.setContentView(scroll);d.setCanceledOnTouchOutside(false);return d;
    }
    static void show(MainActivity a,Dialog d){
        d.show();Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.40f);int width=Math.min(a.dp(380),a.getResources().getDisplayMetrics().widthPixels-a.dp(32));w.setLayout(width,-2);w.setGravity(Gravity.CENTER);}
    }
}
