package com.avrora.mobile;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Native, scalable version of the approved neon-glass exit design. */
final class ExitConfirm {
    private static GradientDrawable surface(MainActivity a,int[] colors,int radius,int border){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,colors);
        d.setCornerRadius(a.dp(radius));
        if(border!=0)d.setStroke(a.dp(1),border);
        return d;
    }

    private static final class Glass extends Drawable {
        final MainActivity a;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glass(MainActivity a){this.a=a;}
        @Override public void draw(Canvas c){
            Rect bounds=getBounds();float w=bounds.width(),h=bounds.height();
            if(w<2||h<2)return;
            int save=c.save();c.translate(bounds.left,bounds.top);
            float inset=a.dp(1),radius=a.dp(26);
            RectF rect=new RectF(inset,inset,w-inset,h-inset);
            Path clip=new Path();clip.addRoundRect(rect,radius,radius,Path.Direction.CW);
            c.clipPath(clip);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,0,w,h,a.amoled()?new int[]{0xfa071416,0xf5081114,0xfa081b1e}:new int[]{0xfa142a30,0xf514212b,0xfa10292c},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(rect,radius,radius,paint);
            paint.setShader(new RadialGradient(w*.96f,h*.05f,Math.max(w,h)*.43f,new int[]{0x9940e8e4,0x3317a9ac,0x0017a9ac},null,Shader.TileMode.CLAMP));c.drawRect(rect,paint);
            paint.setShader(new RadialGradient(w*.04f,h*.98f,Math.max(w,h)*.42f,new int[]{0x7031dcd5,0x2225a7a5,0x0025a7a5},null,Shader.TileMode.CLAMP));c.drawRect(rect,paint);
            Path upper=new Path();upper.moveTo(w*.69f,0);upper.cubicTo(w*.85f,h*.04f,w*.91f,h*.22f,w,h*.26f);upper.lineTo(w,0);upper.close();
            paint.setShader(new LinearGradient(0,0,0,h*.27f,0x4449e6de,0x1115a7a4,Shader.TileMode.CLAMP));c.drawPath(upper,paint);
            Path lower=new Path();lower.moveTo(0,h*.75f);lower.cubicTo(w*.12f,h*.83f,w*.23f,h*.99f,w*.47f,h);lower.lineTo(0,h);lower.close();
            paint.setShader(new LinearGradient(0,h*.72f,w*.43f,h,0x3837ddd5,0x0015a7a4,Shader.TileMode.CLAMP));c.drawPath(lower,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(a.dp(1));paint.setShader(new LinearGradient(w*.65f,0,w,h*.30f,0x0038dcd5,0xbb55efea,Shader.TileMode.CLAMP));c.drawPath(upper,paint);
            paint.setShader(new LinearGradient(0,h*.75f,w*.45f,h,0xaa49e9e1,0x0038dcd5,Shader.TileMode.CLAMP));c.drawPath(lower,paint);
            paint.setShader(null);c.restoreToCount(save);
            save=c.save();c.translate(bounds.left,bounds.top);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(a.dp(1));paint.setShader(new LinearGradient(0,0,w,h,new int[]{0xff49c9c7,0xff75f4eb,0xff20777b,0xff55d6d5},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(rect,radius,radius,paint);paint.setShader(null);c.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    static Dialog create(MainActivity a,Runnable exit){
        Dialog d=new Dialog(a);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(a.dp(22),a.dp(22),a.dp(22),a.dp(20));l.setBackground(new Glass(a));
        LinearLayout header=new LinearLayout(a);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout emblem=new FrameLayout(a);
        emblem.setBackground(surface(a,new int[]{0xff163d40,0xff0a2327,0xff103437},14,0xff318887));
        ImageView glyph=new ImageView(a);glyph.setImageDrawable(a.new Glyph("exit"));
        emblem.addView(glyph,new FrameLayout.LayoutParams(a.dp(32),a.dp(32),Gravity.CENTER));
        header.addView(emblem,new LinearLayout.LayoutParams(a.dp(48),a.dp(48)));
        TextView title=a.label("Выйти из AVRORA?",22,a.fg);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,-2,1);titleParams.leftMargin=a.dp(14);header.addView(title,titleParams);
        l.addView(header,new LinearLayout.LayoutParams(-1,-2));
        TextView note=a.label("Открытые вкладки, закладки, быстрый доступ и настройки сохранятся."+a.exitPrivacyNote(),16,0xffe4edef);
        note.setLineSpacing(a.dp(3),1f);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=a.dp(16);np.bottomMargin=a.dp(22);l.addView(note,np);
        LinearLayout actions=new LinearLayout(a);actions.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        Button cancel=a.button("Отмена",d::dismiss);cancel.setTextSize(15);cancel.setTextColor(0xff9edbda);
        cancel.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3355d6d5),surface(a,new int[]{Color.TRANSPARENT,Color.TRANSPARENT},14,0),null));
        actions.addView(cancel,new LinearLayout.LayoutParams(0,a.dp(48),1));
        Button yes=a.button("Выйти",()->{});yes.setTextSize(16);yes.setTypeface(Typeface.DEFAULT,Typeface.BOLD);yes.setTextColor(a.fg);
        yes.setBackground(new RippleDrawable(ColorStateList.valueOf(0x4470fff4),surface(a,new int[]{0xff247f81,0xff0b343a,0xff19686c},15,0xff65f8ef),null));
        yes.setElevation(a.dp(3));
        if(android.os.Build.VERSION.SDK_INT>=28){yes.setOutlineAmbientShadowColor(a.teal);yes.setOutlineSpotShadowColor(a.teal);}
        yes.setOnClickListener(v->{yes.setEnabled(false);d.dismiss();exit.run();});
        LinearLayout.LayoutParams yp=new LinearLayout.LayoutParams(0,a.dp(48),1);yp.leftMargin=a.dp(10);actions.addView(yes,yp);
        l.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(a);scroll.setClipToPadding(false);scroll.addView(l,new ScrollView.LayoutParams(-1,-2));
        d.setContentView(scroll);d.setCanceledOnTouchOutside(true);return d;
    }
    static void show(MainActivity a,Dialog d){
        d.show();Window w=d.getWindow();if(w==null)return;
        w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.30f);
        int width=Math.min(a.dp(420),a.getResources().getDisplayMetrics().widthPixels-a.dp(32));
        w.setLayout(width,-2);w.setGravity(Gravity.CENTER);
    }
}
