package com.avrora.mobile;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.io.ByteArrayOutputStream;

final class QuickAccess {
    static final int MAX=16;
    static final String KEY="quick";
    final MainActivity a;
    final android.util.LruCache<String,Bitmap> icons=new android.util.LruCache<>(32);
    static final class Preset {
        final String name,url,host,mark,group;final int color;
        Preset(String n,String u,String m,int c,String g){name=n;url=u;host=host(u);mark=m;color=c;group=g;}
    }
    static final Preset[] CATALOG={
        new Preset("ВКонтакте","https://vk.com","VK",0xff0077ff,"Соцсети и общение"),
        new Preset("Telegram","https://web.telegram.org","TG",0xff229ed9,"Соцсети и общение"),
        new Preset("Одноклассники","https://ok.ru","OK",0xffee8208,"Соцсети и общение"),
        new Preset("Gmail","https://mail.google.com","M",0xfffafafa,"Почта"),
        new Preset("Mail","https://mail.ru","@",0xff005ff9,"Почта"),
        new Preset("Яндекс Почта","https://mail.yandex.ru","ЯП",0xffe44734,"Почта"),
        new Preset("Авито","https://www.avito.ru","AV",0xfff7f7f7,"Покупки"),
        new Preset("Wildberries","https://www.wildberries.ru","WB",0xffa51b91,"Покупки"),
        new Preset("Ozon","https://www.ozon.ru","OZ",0xff005bff,"Покупки"),
        new Preset("Яндекс Маркет","https://market.yandex.ru","ЯМ",0xffffd631,"Покупки"),
        new Preset("Дзен","https://dzen.ru","DZ",0xff171717,"Видео и новости"),
        new Preset("YouTube","https://www.youtube.com","YT",0xffeb1727,"Видео и новости"),
        new Preset("Rutube","https://rutube.ru","R",0xff162033,"Видео и новости"),
        new Preset("Яндекс","https://yandex.ru","Я",0xffe83930,"Поиск и другое"),
        new Preset("Google","https://www.google.com","G",0xfffafafa,"Поиск и другое"),
        new Preset("Википедия","https://www.wikipedia.org","W",0xffe7e7e7,"Поиск и другое"),
        new Preset("Яндекс Карты","https://yandex.ru/maps/","MAP",0xffe44734,"Поиск и другое"),
        new Preset("Госуслуги","https://www.gosuslugi.ru","ГУ",0xff1762be,"Поиск и другое"),
        new Preset("GitHub","https://github.com","GH",0xff24292f,"Поиск и другое")
    };
    QuickAccess(MainActivity activity){a=activity;}
    static String host(String url){try{String h=Uri.parse(url).getHost();return h==null?"":h.toLowerCase(Locale.ROOT).replaceFirst("^www[.]","");}catch(Exception e){return "";}}
    static String normalized(String raw){
        if(raw==null)return null;String s=raw.trim();if(s.length()==0||s.length()>2048)return null;
        if(!s.contains("://"))s="https://"+s;
        try{java.net.URI u=new java.net.URI(s);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||!u.getHost().contains(".")||u.getUserInfo()!=null)return null;
            return new java.net.URI("https",null,u.getHost().toLowerCase(Locale.ROOT),u.getPort(),u.getPath()==null||u.getPath().isEmpty()?"/":u.getPath(),u.getQuery(),u.getFragment()).toASCIIString();
        }catch(Exception e){return null;}
    }
    static String identity(String url){String n=normalized(url);return n==null?url:n;}
    static Preset preset(String url){
        String h=host(url);
        if(h.equals("yandex.ru")&&Uri.parse(url).getPath()!=null&&Uri.parse(url).getPath().startsWith("/maps"))return CATALOG[16];
        for(Preset p:CATALOG)if(h.equals(p.host)&&!p.mark.equals("MAP"))return p;
        return null;
    }
    ArrayList<String> saved(){ArrayList<String> links=a.items(KEY);if(!a.prefs.contains(KEY))links.addAll(Arrays.asList("https://yandex.ru","https://www.google.com","https://www.wikipedia.org"));return links;}
    int revision(){return a.prefs.getInt("quick_revision",0);}
    String nameKey(String url){return "quick_name:"+identity(url);}
    String name(String url){String custom=a.prefs.getString(nameKey(url),"");if(!custom.isEmpty())return custom;Preset p=preset(url);return p==null?host(url):p.name;}
    boolean contains(ArrayList<String> links,String url){String key=identity(url);for(String s:links)if(identity(s).equals(key))return true;return false;}
    boolean hasPreset(ArrayList<String> links,Preset p){for(String u:links){if(preset(u)==p)return true;}return false;}
    void persist(ArrayList<String> links){a.prefs.edit().putString(KEY,android.text.TextUtils.join("\n",links)).putInt("quick_revision",revision()+1).apply();if(a.current!=null&&a.current.url.isEmpty())a.home();}
    void add(String url,String label,Dialog parent,boolean catalog){
        ArrayList<String> links=saved();if(links.size()>=MAX){message("Можно сохранить до "+MAX+" сайтов.");return;}
        if(contains(links,url)){message("Этот сайт уже добавлен.");return;}
        if(!label.isEmpty())a.prefs.edit().putString(nameKey(url),label).apply();
        links.add(url);persist(links);if(parent!=null)parent.dismiss();show(catalog);
    }
    void message(String s){Toast.makeText(a,s,Toast.LENGTH_SHORT).show();}
    Bitmap icon(String url){
        Preset p=preset(url);String h=host(url),key=p==null?"site:"+h:p.mark;
        Bitmap cached=icons.get(key);if(cached!=null)return cached;
        Bitmap bitmap=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bitmap);Paint paint=new Paint(3);
        paint.setColor(p==null?0xff24343e:p.color);c.drawRoundRect(0,0,96,96,23,23,paint);
        String mark=p==null?(h.isEmpty()?"?":h.substring(0,1).toUpperCase(Locale.ROOT)):p.mark;
        switch(mark){
            case "AV":
                dot(c,paint,33,33,14,0xff00aaff);dot(c,paint,64,33,9,0xffa169f7);dot(c,paint,33,64,9,0xff8ad01e);dot(c,paint,64,64,15,0xffff4053);break;
            case "TG":
                path(c,paint,0xffffffff,new float[]{18,45,79,20,65,75,47,60,37,70,37,53,18,45});path(c,paint,0xffc7e9f8,new float[]{37,53,67,32,47,60,37,70});break;
            case "YT":
                path(c,paint,0xffffffff,new float[]{39,28,69,48,39,68});break;
            case "DZ":
                Path d=new Path();d.moveTo(48,13);d.cubicTo(51,36,60,45,83,48);d.cubicTo(60,51,51,60,48,83);d.cubicTo(45,60,36,51,13,48);d.cubicTo(36,45,45,36,48,13);d.close();paint.setColor(Color.WHITE);c.drawPath(d,paint);break;
            case "M":
                stroke(c,paint,0xff4285f4,23,69,23,29);stroke(c,paint,0xff34a853,73,69,73,29);stroke(c,paint,0xffea4335,23,29,48,49);stroke(c,paint,0xffea4335,48,49,73,29);break;
            case "G":letter(c,paint,"G",0xff4285f4,52);break;
            case "MAP":dot(c,paint,48,40,22,Color.WHITE);path(c,paint,Color.WHITE,new float[]{29,48,67,48,48,77});dot(c,paint,48,40,8,0xffe44734);break;
            case "W":letter(c,paint,"W",0xff262626,43);break;
            case "ЯМ":letter(c,paint,"ЯМ",0xff202020,35);break;
            default:letter(c,paint,mark,Color.WHITE,mark.length()==1?50:34);break;
        }
        icons.put(key,bitmap);return bitmap;
    }
    static void dot(Canvas c,Paint p,float x,float y,float r,int color){p.setColor(color);c.drawCircle(x,y,r,p);}
    static void path(Canvas c,Paint p,int color,float[] coords){Path q=new Path();q.moveTo(coords[0],coords[1]);for(int i=2;i<coords.length;i+=2)q.lineTo(coords[i],coords[i+1]);q.close();p.setColor(color);c.drawPath(q,p);}
    static void stroke(Canvas c,Paint p,int color,float x,float y,float x2,float y2){p.setColor(color);p.setStrokeWidth(9);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    static void letter(Canvas c,Paint p,String text,int color,float size){p.setColor(color);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);c.drawText(text,48,48-(p.ascent()+p.descent())/2,p);}
    String html(){
        StringBuilder out=new StringBuilder();for(String url:saved()){if(normalized(url)==null)continue;ByteArrayOutputStream bytes=new ByteArrayOutputStream();icon(url).compress(Bitmap.CompressFormat.PNG,100,bytes);
            String data=android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
            out.append("<a href='").append(a.esc(url)).append("'><span class='tile'><img alt='' src='data:image/png;base64,").append(data).append("'></span><span class='quick-name'>").append(a.esc(name(url))).append("</span></a>");
        }
        out.append("<a href='avrora://quick' aria-label='Управление быстрым доступом'><span class='tile add'>+</span><span class='quick-name'>Добавить</span></a>");return out.toString();
    }
    Button small(String text,String description,Runnable run){Button b=a.button(text,run);b.setTextSize(15);b.setContentDescription(description);return b;}
    GradientDrawable border(int color,int radius,int stroke){GradientDrawable b=a.rounded(color,radius);b.setStroke(a.dp(1),stroke);return b;}
    void heading(LinearLayout l,String text){TextView v=a.label(text,13,a.muted);v.setPadding(a.dp(4),a.dp(15),0,a.dp(7));l.addView(v);}
    void show(boolean catalog){
        Dialog d=new Dialog(a);LinearLayout l=a.sheet(d,"Быстрый доступ");ArrayList<String> links=saved();
        TextView hint=a.label("Сохранено "+links.size()+" из "+MAX+" · домашняя страница",13,a.muted);hint.setPadding(0,0,0,a.dp(10));l.addView(hint);
        LinearLayout nav=a.row();nav.setBackgroundColor(Color.TRANSPARENT);Button mine=small("Мои сайты","Мои сайты",()->{if(catalog){d.dismiss();show(false);}}),all=small("Каталог","Каталог сайтов",()->{if(!catalog){d.dismiss();show(true);}});
        mine.setBackground(border(catalog?a.bg:0xff183c40,12,catalog?a.line:a.teal));all.setBackground(border(catalog?0xff183c40:a.bg,12,catalog?a.teal:a.line));
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,a.dp(44),1);left.rightMargin=a.dp(6);nav.addView(mine,left);nav.addView(all,new LinearLayout.LayoutParams(0,a.dp(44),1));l.addView(nav);
        if(catalog){
            heading(l,"Выберите популярный сервис");String group="";
            for(Preset p:CATALOG){if(!p.group.equals(group)){group=p.group;heading(l,group);}boolean added=hasPreset(links,p);item(l,p.url,p.name,added?"✓":"+",
                added?"Уже добавлено":"Добавить "+p.name,()->{if(added)message("Сервис уже добавлен.");else add(p.url,"",d,true);},()->{if(added)message("Сервис уже добавлен.");else add(p.url,"",d,true);},false,added);}
            a.action(l,"+ Добавить другой сайт",()->custom(d,true));
        }else{
            heading(l,"Ваши ярлыки · нажмите для открытия");
            if(links.isEmpty()){TextView empty=a.label("Здесь появятся любимые сайты.",15,a.muted);empty.setPadding(0,a.dp(15),0,a.dp(15));l.addView(empty);}
            for(String url:links)item(l,url,name(url),"−","Удалить "+name(url),()->confirm(d,url),()->{d.dismiss();a.go(url);},true,false);
            a.action(l,"+ Добавить из каталога",()->{d.dismiss();show(true);});a.action(l,"+ Добавить свой сайт",()->custom(d,false));
        }
        a.action(l,"Готово",d::dismiss);d.show();d.getWindow().setLayout(-1,-2);
    }
    void item(LinearLayout l,String url,String name,String mark,String desc,Runnable action,Runnable open,boolean remove,boolean added){
        LinearLayout row=a.row();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(10),a.dp(8),a.dp(8),a.dp(8));row.setBackground(border(a.bg,16,a.line));
        ImageView iconView=new ImageView(a);iconView.setImageBitmap(icon(url));iconView.setContentDescription(null);row.addView(iconView,new LinearLayout.LayoutParams(a.dp(44),a.dp(44)));
        LinearLayout info=new LinearLayout(a);info.setOrientation(1);info.setPadding(a.dp(12),0,a.dp(6),0);TextView title=a.label(name,16,a.fg);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(title);
        TextView domain=a.label(host(url),12,a.muted);domain.setMaxLines(1);domain.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(domain);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        info.setOnClickListener(v->open.run());iconView.setOnClickListener(v->open.run());row.setOnClickListener(v->open.run());
        Button b=small(mark,desc,action);b.setTextSize(22);b.setTextColor(remove?0xffffa4a4:added?a.muted:a.teal);b.setBackground(border(a.panel,13,a.line));b.setEnabled(!added);row.addView(b,new LinearLayout.LayoutParams(a.dp(48),a.dp(48)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=a.dp(7);l.addView(row,lp);
    }
    void confirm(Dialog parent,String url){
        new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Удалить ярлык?").setMessage(name(url)+" исчезнет с домашней страницы. История и закладки не изменятся.")
        .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(x,y)->{ArrayList<String> links=saved();links.remove(url);a.prefs.edit().remove(nameKey(url)).apply();persist(links);parent.dismiss();show(false);}).show();
    }
    void custom(Dialog parent,boolean catalog){
        LinearLayout form=new LinearLayout(a);form.setOrientation(1);form.setPadding(a.dp(20),a.dp(4),a.dp(20),a.dp(4));EditText title=new EditText(a);title.setSingleLine(true);title.setHint("Название (необязательно)");title.setTextColor(a.fg);title.setHintTextColor(a.muted);title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        EditText url=new EditText(a);url.setSingleLine(true);url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);url.setHint("https://example.com");url.setTextColor(a.fg);url.setHintTextColor(a.muted);url.setImeOptions(EditorInfo.IME_ACTION_DONE);form.addView(title);form.addView(url);
        AlertDialog d=new AlertDialog.Builder(a,a.dialogTheme()).setTitle("Добавить сайт").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Добавить",null).create();
        d.setOnShowListener(x->{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String u=normalized(url.getText().toString());if(u==null){url.setError("Введите корректный HTTPS-адрес");return;}ArrayList<String> links=saved();if(contains(links,u)){url.setError("Этот сайт уже есть");return;}if(links.size()>=MAX){message("Достигнут лимит сайтов");return;}d.dismiss();add(u,title.getText().toString().trim(),parent,catalog);});url.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_DONE){d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();return true;}return false;});});d.show();
    }
}
