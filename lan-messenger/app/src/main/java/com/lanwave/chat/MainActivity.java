package com.lanwave.chat;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.wifi.WifiManager;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class MainActivity extends Activity {
    static final int PORT=38765, PICK_FILE=41, LOC_REQ=42, PICK_PROFILE=43, PICK_WALLPAPER=44, PICK_SPACE_AVATAR=47;
    LinearLayout root, messages, topBar, composer, attachPanel, homeTabs;
    int selectedHomeTab=0;
    ScrollView scroll;
    EditText input;
    TextView status, title;
    boolean dark=false, hosting=false, connected=false;
    String nickname="کاربر", profileId="", profilePhoto="", profilePhotoData="", wallpaperUri="";
    org.json.JSONArray savedSpaces=new org.json.JSONArray(), savedContacts=new org.json.JSONArray();
    ServerSocket server;
    Socket client;
    PrintWriter clientOut;
    final List<Socket> peers=new CopyOnWriteArrayList<>();
    final List<JSONObject> history=new ArrayList<>();
    JSONObject replyTarget, pendingSpacePhoto;
    String pinnedMessage="";
    int bg=0xfff2f5f9, card=Color.WHITE, ink=0xff17212b, muted=0xff75818d, accent=0xff3390ec;
    @Override public void onCreate(Bundle b){super.onCreate(b);android.content.SharedPreferences pref=getSharedPreferences("lanwave",MODE_PRIVATE);nickname=pref.getString("nickname","کاربر");profileId=pref.getString("profile_id","");if(profileId.isEmpty()){profileId=String.valueOf(100000000+new Random().nextInt(900000000));pref.edit().putString("profile_id",profileId).apply();}profilePhoto=pref.getString("profile_photo","");profilePhotoData=pref.getString("profile_photo_data","");wallpaperUri=pref.getString("wallpaper_uri","");try{savedSpaces=new org.json.JSONArray(pref.getString("spaces","[]"));savedContacts=new org.json.JSONArray(pref.getString("contacts","[]"));}catch(Exception ignored){}buildHomeUi();showConnectDialog();}
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
    View avatarView(String uri,String fallback,int size){
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(dark?0xff29445b:0xffe3f1ff);
        frame.setBackground(circle);
        TextView mark=text(fallback,Math.max(14,size/2),accent);mark.setGravity(Gravity.CENTER);
        frame.addView(mark,new android.widget.FrameLayout.LayoutParams(-1,-1));
        if(uri!=null&&!uri.isEmpty()){
            try{android.graphics.Bitmap bitmap=uri.startsWith("data64:")?BitmapFactory.decodeByteArray(android.util.Base64.decode(uri.substring(7),android.util.Base64.DEFAULT),0,android.util.Base64.decode(uri.substring(7),android.util.Base64.DEFAULT).length):BitmapFactory.decodeStream(getContentResolver().openInputStream(android.net.Uri.parse(uri)));
                if(bitmap!=null){ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    GradientDrawable mask=new GradientDrawable();mask.setShape(GradientDrawable.OVAL);image.setBackground(mask);image.setClipToOutline(true);
                    frame.addView(image,new android.widget.FrameLayout.LayoutParams(-1,-1));}
            }catch(Exception ignored){}
        }
        return frame;
    }
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(12);b.setAllCaps(false);return b;}
    void buildHomeUi(){
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);setContentView(root);
        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);topBar.setPadding(20,18,20,14);topBar.setBackgroundColor(card);
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);
        title=text("LanWave",27,ink);title.setTypeface(null,Typeface.BOLD);
        status=text(hosting?"● میزبان • "+localIp():connected?"● متصل به شبکه محلی":"● پیام‌رسان محلی",12,connected?0xff20a66a:muted);
        brand.addView(title);brand.addView(status);topBar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button search=button("⌕");search.setTextSize(24);search.setTextColor(ink);search.setBackground(shape(bg,40));search.setOnClickListener(v->searchDialog());topBar.addView(search,new LinearLayout.LayoutParams(46,46));
        View profile=avatarView(profilePhoto,"👤",46);profile.setOnClickListener(v->profileDialog());LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(46,46);pp.setMargins(8,0,0,0);topBar.addView(profile,pp);
        Button settings=button("⚙");settings.setTextSize(20);settings.setTextColor(ink);settings.setBackground(shape(bg,40));settings.setOnClickListener(v->optionsDialog());LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(46,46);sp.setMargins(8,0,0,0);topBar.addView(settings,sp);
        root.addView(topBar);
        LinearLayout hero=new LinearLayout(this);hero.setOrientation(1);hero.setPadding(20,18,20,18);hero.setBackground(shape(dark?0xff263f58:0xffe3f1ff,22));
        TextView hello=text("ارتباط نزدیک، ساده و سریع",19,dark?Color.WHITE:0xff174a78);hello.setTypeface(null,Typeface.BOLD);hero.addView(hello);
        TextView sub=text("گفتگوهای محلی خودت را مدیریت کن",13,dark?0xffd5e7f8:0xff47718f);sub.setPadding(0,5,0,12);hero.addView(sub);
        Button connect=button(connected?"＋ گفتگوی جدید":"＋ ساخت اتاق یا اتصال");connect.setTextColor(Color.WHITE);connect.setTextSize(14);connect.setBackground(shape(accent,28));connect.setOnClickListener(v->showConnectDialog());hero.addView(connect,new LinearLayout.LayoutParams(-1,48));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.setMargins(14,14,14,10);root.addView(hero,hp);
        homeTabs=new LinearLayout(this);homeTabs.setPadding(8,5,8,5);homeTabs.setBackgroundColor(card);root.addView(homeTabs);
        View divider=new View(this);divider.setBackgroundColor(dark?0xff344452:0xffe2e8ef);root.addView(divider,new LinearLayout.LayoutParams(-1,1));
        showHomeTab(selectedHomeTab);applyWallpaper();
    }
    void showHomeTab(int tab){
        if(root==null)return;selectedHomeTab=tab;
        if(homeTabs!=null){String[] labels={"همه","شخصی","گروه‌ها","بایگانی"};homeTabs.removeAllViews();for(int i=0;i<labels.length;i++){final int n=i;TextView t=text(labels[i],13,i==tab?accent:muted);t.setTypeface(null,i==tab?Typeface.BOLD:Typeface.NORMAL);t.setGravity(Gravity.CENTER);t.setPadding(8,12,8,12);t.setOnClickListener(v->showHomeTab(n));homeTabs.addView(t,new LinearLayout.LayoutParams(0,-2,1));}}
        View old=root.findViewWithTag("home_content");if(old!=null)root.removeView(old);
        LinearLayout content=new LinearLayout(this);content.setTag("home_content");content.setOrientation(1);content.setPadding(14,14,14,14);
        TextView heading=text(tab==3?"بایگانی":tab==2?"گروه‌ها":tab==1?"گفتگوهای شخصی":"گفتگوهای اخیر",16,ink);heading.setTypeface(null,Typeface.BOLD);heading.setPadding(4,4,4,12);content.addView(heading);
        if(tab!=3 && savedSpaces.length()>0){
            TextView spacesTitle=text("فضاهای من",14,accent);spacesTitle.setTypeface(null,Typeface.BOLD);spacesTitle.setPadding(4,8,4,8);content.addView(spacesTitle);
            for(int si=0;si<savedSpaces.length();si++){JSONObject sp=savedSpaces.optJSONObject(si);if(sp==null)continue;final JSONObject selected=sp;
                LinearLayout spaceRow=new LinearLayout(this);spaceRow.setGravity(Gravity.CENTER_VERTICAL);spaceRow.setPadding(12,10,12,10);spaceRow.setBackground(shape(card,16));
                View av=avatarView(sp.optString("avatar",""),sp.optString("type").equals("channel")?"📢":"👥",48);spaceRow.addView(av,new LinearLayout.LayoutParams(48,48));
                LinearLayout info=new LinearLayout(this);info.setOrientation(1);info.setPadding(10,0,10,0);
                TextView nm=text(sp.optString("name"),15,ink);nm.setTypeface(null,Typeface.BOLD);info.addView(nm);
                org.json.JSONArray members=sp.optJSONArray("members");TextView count=text((sp.optString("type").equals("channel")?"کانال":"گروه")+" · "+(members==null?0:members.length())+" عضو",11,muted);info.addView(count);
                spaceRow.addView(info,new LinearLayout.LayoutParams(0,-2,1));spaceRow.setOnClickListener(v->showSpaceDetail(selected));
                LinearLayout.LayoutParams srp=new LinearLayout.LayoutParams(-1,-2);srp.setMargins(0,0,0,8);content.addView(spaceRow,srp);
            }
        }
        if(tab!=3){
            LinearLayout item=new LinearLayout(this);item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(12,14,12,14);item.setBackground(shape(card,20));item.setElevation(2);
            TextView avatar=text("💬",25,accent);avatar.setGravity(Gravity.CENTER);avatar.setBackground(shape(dark?0xff29445b:0xffe5f1ff,60));item.addView(avatar,new LinearLayout.LayoutParams(56,56));
            LinearLayout details=new LinearLayout(this);details.setOrientation(1);details.setPadding(12,0,12,0);
            TextView name=text("گفتگوی محلی",16,ink);name.setTypeface(null,Typeface.BOLD);details.addView(name);
            String preview=history.isEmpty()?"برای شروع، اتاق بساز یا به میزبان وصل شو":history.get(history.size()-1).optString("body","پیام رسانه‌ای");if(preview.isEmpty())preview="📎 رسانه ارسال شده";if(preview.length()>42)preview=preview.substring(0,42)+"…";
            TextView last=text(preview,12,muted);last.setPadding(0,5,0,0);details.addView(last);item.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout meta=new LinearLayout(this);meta.setOrientation(1);meta.setGravity(Gravity.CENTER);meta.addView(text(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()),10,muted));if(connected)meta.addView(text("● آنلاین",10,0xff20a66a));
            item.addView(meta);item.setOnClickListener(v->openChat());content.addView(item);
            TextView hint=text("برای باز کردن گفتگو روی کارت بزن.",11,muted);hint.setPadding(4,12,4,0);content.addView(hint);
        }else{TextView empty=text("هنوز گفتگوی بایگانی‌شده‌ای نداری.",14,muted);empty.setGravity(Gravity.CENTER);content.addView(empty,new LinearLayout.LayoutParams(-1,180));}
        root.addView(content,root.getChildCount(),new LinearLayout.LayoutParams(-1,0,1));
    }
    void openChat(){history.clear();buildUi();loadHistory();if(history.isEmpty())addSystem("به LanWave خوش آمدید. یک گوشی اتاق را میزبانی کند و بقیه با IP آن متصل شوند.");}
    void buildUi(){
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);setContentView(root);
        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);topBar.setPadding(8,8,14,8);topBar.setBackgroundColor(card);
        Button back=button("‹");back.setTextSize(28);back.setTextColor(accent);back.setOnClickListener(v->buildHomeUi());topBar.addView(back);
        title=text("گفتگوی محلی",18,ink);title.setTypeface(null,Typeface.BOLD);
        status=text("آفلاین • شبکه محلی",11,muted);
        LinearLayout names=new LinearLayout(this);names.setOrientation(1);names.addView(title);names.addView(status);
        topBar.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        Button search=button("⌕");search.setOnClickListener(v->searchDialog());topBar.addView(search);
        Button menu=button("☰");menu.setOnClickListener(v->optionsDialog());topBar.addView(menu);
        root.addView(topBar);
        View line=new View(this);line.setBackgroundColor(0xffdce3ea);root.addView(line,new LinearLayout.LayoutParams(-1,1));
        scroll=new ScrollView(this);scroll.setFillViewport(true);
        messages=new LinearLayout(this);messages.setPadding(12,14,12,14);messages.setOrientation(1);
        scroll.addView(messages);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        composer=new LinearLayout(this);composer.setGravity(Gravity.CENTER_VERTICAL);composer.setPadding(6,6,6,6);composer.setBackgroundColor(card);
        Button plus=button("＋");plus.setTextSize(23);plus.setTextColor(accent);plus.setOnClickListener(v->toggleAttach());composer.addView(plus);
        input=new EditText(this);input.setSingleLine(false);input.setMaxLines(4);input.setTextSize(15);input.setHint("پیام بنویسید…");input.setPadding(12,8,12,8);input.setBackground(shape(bg,28));composer.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        Button emoji=button("☺");emoji.setTextSize(22);emoji.setOnClickListener(v->emojiDialog());composer.addView(emoji);
        Button send=button("➤");send.setTextSize(20);send.setTextColor(Color.WHITE);send.setBackground(shape(accent,40));send.setOnClickListener(v->sendText());composer.addView(send);
        root.addView(composer);
        attachPanel=new LinearLayout(this);attachPanel.setPadding(6,4,6,8);attachPanel.setGravity(Gravity.CENTER);attachPanel.setVisibility(View.GONE);attachPanel.setBackgroundColor(card);
        addAttach("عکس", "image/*");addAttach("ویدئو", "video/*");addAttach("GIF", "image/gif");
        Button sticker=button("ساخت استیکر");sticker.setOnClickListener(v->pickSticker());attachPanel.addView(sticker);
        Button loc=button("موقعیت");loc.setOnClickListener(v->shareLocation());attachPanel.addView(loc);
        Button poll=button("نظرسنجی");poll.setOnClickListener(v->createPoll());attachPanel.addView(poll);
        root.addView(attachPanel);applyWallpaper();

    }
    void addAttach(String label,String mime){Button b=button(label);b.setOnClickListener(v->pick(mime));attachPanel.addView(b);}
    void toggleAttach(){attachPanel.setVisibility(attachPanel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}
    void showConnectDialog(){
        LinearLayout box=new LinearLayout(this);box.setPadding(22,8,22,4);box.setOrientation(1);
        EditText nick=new EditText(this);nick.setHint("نام نمایشی");nick.setText(nickname);box.addView(nick);
        EditText ip=new EditText(this);ip.setHint("IP گوشی میزبان (برای اتصال)");ip.setInputType( android.text.InputType.TYPE_CLASS_TEXT);box.addView(ip);
        new android.app.AlertDialog.Builder(this).setTitle("ورود به شبکه محلی").setMessage("همه گوشی‌ها باید به یک Wi‑Fi وصل باشند. یک گوشی میزبان شود.").setView(box)
        .setPositiveButton("میزبانی اتاق",(d,w)->{nickname=nick.getText().toString().trim();if(nickname.isEmpty())nickname="میزبان";getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("nickname",nickname).apply();openChat();startHost();})
        .setNeutralButton("اتصال به میزبان",(d,w)->{nickname=nick.getText().toString().trim();if(nickname.isEmpty())nickname="کاربر";getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("nickname",nickname).apply();openChat();connect(ip.getText().toString().trim());})
        .setNegativeButton("بعداً",(d,w)->{}).show();
    }
    String localIp(){
        try{WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);int x=wm.getConnectionInfo().getIpAddress();return (x&255)+"."+((x>>8)&255)+"."+((x>>16)&255)+"."+((x>>24)&255);}catch(Exception e){return "IP نامشخص";}
    }
    void setStatus(String s){runOnUiThread(()->status.setText(s));}
    void startHost(){
        new Thread(()->{try{server=new ServerSocket(PORT);hosting=true;connected=true;setStatus("میزبان • "+localIp()+":"+PORT);while(!server.isClosed()){Socket s=server.accept();peers.add(s);sendHistoryToPeer(s);new Thread(()->readSocket(s,true)).start();}}catch(Exception e){setStatus("خطای میزبان: "+e.getMessage());}}).start();
        addSystem("اتاق ساخته شد. IP میزبان: "+localIp()+" | پورت "+PORT);
    }
    void connect(String ip){
        if(ip.isEmpty()){addSystem("IP وارد نشده است.");return;}
        new Thread(()->{try{client=new Socket();client.connect(new InetSocketAddress(ip,PORT),6000);clientOut=new PrintWriter(new OutputStreamWriter(client.getOutputStream(),"UTF-8"),true);connected=true;setStatus("متصل به "+ip);sendPacket(packet("system",nickname+" وارد گفتگو شد."));readSocket(client,false);}catch(Exception e){setStatus("اتصال ناموفق");addSystem("اتصال برقرار نشد: "+e.getMessage());}}).start();
    }
    void sendHistoryToPeer(Socket socket){
        try{PrintWriter out=new PrintWriter(new OutputStreamWriter(socket.getOutputStream(),"UTF-8"),true);synchronized(history){for(JSONObject item:history)out.println(item.toString());}
            JSONObject sync=new JSONObject();sync.put("type","spaces_sync");sync.put("body",savedSpaces.toString());sync.put("from",nickname);sync.put("id",UUID.randomUUID().toString());out.println(sync.toString());
        }catch(Exception e){try{socket.close();}catch(Exception ignored){}}
    }
    boolean hasMessage(String id){if(id==null||id.isEmpty())return false;for(JSONObject item:history)if(id.equals(item.optString("id")))return true;return false;}
    void readSocket(Socket s,boolean fromHost){
        try{BufferedReader r=new BufferedReader(new InputStreamReader(s.getInputStream(),"UTF-8"));String line;while((line=r.readLine())!=null){JSONObject p=new JSONObject(line);if(fromHost)broadcast(line,s);receive(p);}}catch(Exception e){}finally{if(fromHost)peers.remove(s);}
    }
    synchronized void broadcast(String line,Socket except){ArrayList<Socket> snapshot=new ArrayList<>(peers);ArrayList<Socket> failed=new ArrayList<>();for(Socket p:snapshot){if(p==except)continue;try{PrintWriter o=new PrintWriter(new OutputStreamWriter(p.getOutputStream(),"UTF-8"),true);o.println(line);if(o.checkError())failed.add(p);}catch(Exception e){failed.add(p);}}for(Socket p:failed){peers.remove(p);try{p.close();}catch(Exception ignored){}}}
    JSONObject packet(String type,String body){JSONObject p=new JSONObject();try{p.put("type",type);p.put("body",body);p.put("from",nickname);p.put("fromId",profileId);p.put("profilePhoto",profilePhotoData.isEmpty()?profilePhoto:"data64:"+profilePhotoData);p.put("id",UUID.randomUUID().toString());p.put("time",new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));}catch(Exception e){}return p;}
    void sendPacket(JSONObject p){
        if(p==null)return;
        final String line=p.toString();
        if(hosting){
            receive(p);
            // Socket writes must never block the UI thread.
            new Thread(()->broadcast(line,null),"LanWave-send").start();
        }else if(clientOut!=null){
            receive(p);
            final PrintWriter out=clientOut;
            new Thread(()->{synchronized(out){out.println(line);if(out.checkError())setStatus("ارسال ناموفق؛ اتصال را بررسی کنید");}},"LanWave-send").start();
        }else{
            addSystem("اول به یک اتاق وصل شوید یا میزبانی را شروع کنید.");
        }
    }
    void receive(JSONObject p){
        if(p==null)return;
        runOnUiThread(()->{
            try{
                String type=p.optString("type"),target=p.optString("target");
                if(type.equals("spaces_sync")){try{mergeSpaces(new org.json.JSONArray(p.optString("body","[]")));}catch(Exception ignored){}return;}
                if(type.equals("space_update")){try{upsertSpace(new JSONObject(p.optString("body","{}")));}catch(Exception ignored){}return;}
                if(type.equals("edit")){for(JSONObject item:history)if(item.optString("id").equals(target)){try{item.put("body",p.optString("body"));item.put("edited",true);}catch(Exception e){}}refreshMessages();persistHistory();return;}
                if(type.equals("delete")){for(int i=history.size()-1;i>=0;i--)if(history.get(i).optString("id").equals(target))history.remove(i);refreshMessages();persistHistory();return;}
                if(type.equals("reaction")){for(JSONObject item:history)if(item.optString("id").equals(target)){try{org.json.JSONArray a=item.optJSONArray("reactions");if(a==null)a=new org.json.JSONArray();JSONObject reaction=new JSONObject();reaction.put("from",p.optString("from"));reaction.put("emoji",p.optString("emoji","❤️"));a.put(reaction);item.put("reactions",a);}catch(Exception e){}}refreshMessages();persistHistory();return;}
                if(type.equals("vote")){applyVote(p);refreshMessages();persistHistory();return;}
                if(hasMessage(p.optString("id")))return;
                render(p);
                persistHistory();
            }catch(Throwable error){
                android.util.Log.e("LanWave","Message receive/render failed",error);
                Toast.makeText(MainActivity.this,"نمایش پیام با خطا روبه‌رو شد",Toast.LENGTH_LONG).show();
            }
        });
    }
    void refreshMessages(){if(messages==null)return;messages.removeAllViews();ArrayList<JSONObject> snapshot=new ArrayList<>(history);for(JSONObject item:snapshot)renderWithoutHistory(item);}
    String replyPreview(JSONObject source){
        String type=source.optString("type","text"),body=source.optString("body","");
        if(type.equals("image")||type.equals("video")||type.equals("gif")||type.equals("sticker"))return type.equals("sticker")?"🧩 استیکر":type.equals("video")?"🎬 ویدئو":type.equals("gif")?"🎞 GIF":"🖼 تصویر";
        if(type.equals("poll")){try{return "📊 "+new JSONObject(body).optString("question","نظرسنجی");}catch(Exception ignored){return "📊 نظرسنجی";}}
        if(type.equals("location"))return "📍 موقعیت مکانی";
        if(type.equals("deleted")||source.optBoolean("deleted"))return "پیام حذف‌شده";
        body=body.replace("\\n"," ").trim();
        return body.length()>100?body.substring(0,100)+"…":body;
    }
    void sendText(){
        if(input==null)return;
        String s=input.getText().toString().trim();
        if(s.isEmpty())return;
        try{
            JSONObject p=packet("text",s);
            if(replyTarget!=null){
                p.put("replyText",replyPreview(replyTarget));
                p.put("replyFrom",replyTarget.optString("from"));
                p.put("replyId",replyTarget.optString("id"));
            }
            sendPacket(p);
            input.setText("");
            replyTarget=null;
            input.setHint("پیام بنویسید…");
        }catch(Throwable error){
            android.util.Log.e("LanWave","Text send failed",error);
            Toast.makeText(this,"ارسال پیام ناموفق بود",Toast.LENGTH_LONG).show();
        }
    }
    void messageActions(JSONObject p){
        boolean mine=p.optString("from").equals(nickname);
        ArrayList<String> labels=new ArrayList<>();
        labels.add("پاسخ به پیام");labels.add("❤️ واکنش");labels.add("👍 واکنش");labels.add("😂 واکنش");
        labels.add("📌 سنجاق پیام");labels.add("🔖 ذخیره در پیام‌های نشان‌شده");labels.add("کپی متن");
        labels.add("حذف از این دستگاه");
        if(mine&&!p.optBoolean("deleted")){labels.add("ویرایش پیام");labels.add("حذف برای همه");}
        String[] actions=labels.toArray(new String[0]);
        new android.app.AlertDialog.Builder(this).setTitle("عملیات پیام").setItems(actions,(d,w)->{
            String action=actions[w];
            if(w==0){replyTarget=p;input.setHint("پاسخ به "+p.optString("from")+"…");input.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);}
            else if(w>=1&&w<=3){JSONObject r=packet("reaction","");try{r.put("target",p.optString("id"));r.put("emoji",new String[]{"❤️","👍","😂"}[w-1]);}catch(Exception e){}sendPacket(r);}
            else if(action.startsWith("📌")){sendPacket(packet("pin",p.optString("from")+": "+p.optString("body")));}
            else if(action.startsWith("🔖")){saveBookmarked(p);}
            else if(action.equals("کپی متن")){android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("message",p.optString("body")));Toast.makeText(this,"متن کپی شد",Toast.LENGTH_SHORT).show();}
            else if(action.equals("ویرایش پیام")){editMessage(p);}
            else if(action.equals("حذف از این دستگاه")){removeMessageLocal(p.optString("id"));}
            else if(action.equals("حذف برای همه")){JSONObject del=packet("delete","");try{del.put("target",p.optString("id"));}catch(Exception e){}sendPacket(del);}
        }).show();
    }
    void removeMessageLocal(String id){for(int i=history.size()-1;i>=0;i--)if(history.get(i).optString("id").equals(id))history.remove(i);refreshMessages();persistHistory();}
    void applyVote(JSONObject event){
        String target=event.optString("target"),choice=event.optString("choice"),voter=event.optString("from");
        for(JSONObject item:history)if(item.optString("id").equals(target)&&item.optString("type").equals("poll")){
            try{JSONObject poll=new JSONObject(item.optString("body"));JSONObject votes=poll.optJSONObject("votes");if(votes==null)votes=new JSONObject();votes.put(voter,choice);poll.put("votes",votes);item.put("body",poll.toString());}catch(Exception e){}
        }
    }
    void editMessage(JSONObject p){
        EditText edit=new EditText(this);edit.setText(p.optString("body"));edit.setMinLines(2);
        new android.app.AlertDialog.Builder(this).setTitle("ویرایش پیام").setView(edit).setPositiveButton("ذخیره",(d,w)->{
            String value=edit.getText().toString().trim();if(value.isEmpty())return;
            JSONObject event=packet("edit",value);try{event.put("target",p.optString("id"));}catch(Exception e){}sendPacket(event);
        }).setNegativeButton("لغو",null).show();
    }
    void saveBookmarked(JSONObject p){
        try{
            String raw=getSharedPreferences("lanwave",MODE_PRIVATE).getString("bookmarks","[]");
            org.json.JSONArray a=new org.json.JSONArray(raw);boolean exists=false;
            for(int i=0;i<a.length();i++)if(a.getJSONObject(i).optString("id").equals(p.optString("id")))exists=true;
            if(!exists)a.put(new JSONObject(p.toString()));
            getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("bookmarks",a.toString()).apply();
            Toast.makeText(this,exists?"این پیام قبلاً ذخیره شده":"پیام ذخیره شد",Toast.LENGTH_SHORT).show();
        }catch(Exception e){Toast.makeText(this,"ذخیره پیام انجام نشد",Toast.LENGTH_SHORT).show();}
    }
    void showBookmarks(){
        try{
            org.json.JSONArray a=new org.json.JSONArray(getSharedPreferences("lanwave",MODE_PRIVATE).getString("bookmarks","[]"));
            StringBuilder out=new StringBuilder();
            for(int i=a.length()-1;i>=0;i--){JSONObject p=a.getJSONObject(i);out.append(p.optString("from")).append(": ").append(p.optString("body")).append("\\n\\n");}
            new android.app.AlertDialog.Builder(this).setTitle("پیام‌های نشان‌شده").setMessage(out.length()==0?"هنوز پیامی ذخیره نکرده‌ای.":out.toString()).setPositiveButton("بستن",null).show();
        }catch(Exception e){}
    }
    void persistHistory(){
        try{
            org.json.JSONArray a=new org.json.JSONArray();
            synchronized(history){for(JSONObject item:history)a.put(new JSONObject(item.toString()));}
            File temp=new File(getFilesDir(),"lanwave_history.tmp");
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(a.toString().getBytes("UTF-8"));out.getFD().sync();}
            File target=new File(getFilesDir(),"lanwave_history.json");
            if(target.exists()&&!target.delete())throw new IOException("cannot replace history");
            if(!temp.renameTo(target))throw new IOException("cannot save history");
        }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"ذخیره تاریخچه ناموفق بود: "+e.getMessage(),Toast.LENGTH_LONG).show());}
    }
    void loadHistory(){
        try{
            File file=new File(getFilesDir(),"lanwave_history.json");
            String raw;
            if(file.exists()){ByteArrayOutputStream out=new ByteArrayOutputStream();try(FileInputStream in=new FileInputStream(file)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);}raw=out.toString("UTF-8");}
            else raw=getSharedPreferences("lanwave",MODE_PRIVATE).getString("history","[]");
            org.json.JSONArray a=new org.json.JSONArray(raw);
            for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);history.add(p);renderLoaded(p);}
            if(!file.exists()&&a.length()>0)persistHistory();
        }catch(Exception e){Toast.makeText(this,"خواندن تاریخچه ممکن نشد: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    void renderLoaded(JSONObject p){int n=history.size();render(p);while(history.size()>n)history.remove(history.size()-1);}
    void addSystem(String s){JSONObject p=packet("system",s);render(p);persistHistory();}
    void render(JSONObject p){
        history.add(p);
        String type=p.optString("type"),from=p.optString("from"),body=p.optString("body");
        if(type.equals("pin")){pinnedMessage=body;status.setText("📌 "+body);return;}
        if(type.equals("reaction"))return;
        if(type.equals("system")){TextView t=text(body,12,muted);t.setGravity(Gravity.CENTER);t.setPadding(8,10,8,10);messages.addView(t);scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));return;}
        boolean mine=p.optString("fromId").equals(profileId)||(p.optString("fromId").isEmpty()&&from.equals(nickname));
        LinearLayout row=new LinearLayout(this);row.setGravity(mine?Gravity.LEFT:Gravity.RIGHT);row.setGravity(Gravity.CENTER_VERTICAL);
        View senderAvatar=avatarView(p.optString("profilePhoto",""),mine?"👤":"🙂",36);
        LinearLayout bubble=new LinearLayout(this);bubble.setOrientation(1);bubble.setPadding(12,8,12,8);bubble.setBackground(shape(mine?(dark?0xff244b68:0xffd8f3dc):card,20));bubble.setElevation(2);
        TextView who=text(mine?"شما":from,11,accent);who.setTypeface(null,Typeface.BOLD);bubble.addView(who);
        if((type.equals("image")||type.equals("video")||type.equals("gif"))&&body.isEmpty()){bubble.addView(text("📎 رسانهٔ قبلی (برای کاهش مصرف حافظه ذخیره نشده)",13,muted));}
        else if(type.equals("sticker")){try{byte[] bytes=android.util.Base64.decode(body,android.util.Base64.DEFAULT);android.graphics.Bitmap bm=BitmapFactory.decodeByteArray(bytes,0,bytes.length);ImageView im=new ImageView(this);im.setImageBitmap(bm);im.setAdjustViewBounds(true);im.setMaxHeight(220);bubble.addView(im);bubble.addView(text("استیکر",10,muted));}catch(Exception e){bubble.addView(text("🧩 استیکر",14,ink));}}
        else if(type.equals("image")){
            try{byte[] bytes=android.util.Base64.decode(body,android.util.Base64.DEFAULT);android.graphics.Bitmap bm=BitmapFactory.decodeByteArray(bytes,0,bytes.length);ImageView im=new ImageView(this);im.setImageBitmap(bm);im.setAdjustViewBounds(true);im.setMaxHeight(280);bubble.addView(im);}catch(Exception e){bubble.addView(text("تصویر پیوست‌شده",14,ink));}
        } else if(type.equals("video")||type.equals("gif")){
            try{
                byte[] bytes=android.util.Base64.decode(body,android.util.Base64.DEFAULT);
                File media=new File(getCacheDir(),"lanwave_"+p.optString("id",UUID.randomUUID().toString())+(type.equals("gif")?".gif":".mp4"));
                try(FileOutputStream fos=new FileOutputStream(media)){fos.write(bytes);}
                if(type.equals("video")){
                    VideoView vv=new VideoView(this);vv.setVideoURI(android.net.Uri.fromFile(media));vv.setMediaController(new android.widget.MediaController(this));vv.setLayoutParams(new LinearLayout.LayoutParams(560,320));bubble.addView(vv);
                }else{
                    android.graphics.Bitmap bm=BitmapFactory.decodeFile(media.getAbsolutePath());
                    if(bm!=null){ImageView im=new ImageView(this);im.setImageBitmap(bm);im.setAdjustViewBounds(true);im.setMaxHeight(260);bubble.addView(im);}else bubble.addView(text("🎞 GIF: "+p.optString("name","فایل GIF"),14,ink));
                }
            }catch(Exception e){bubble.addView(text(type.equals("gif")?"🎞 GIF: "+p.optString("name","فایل"):"▶ ویدئو: "+p.optString("name","فایل"),14,ink));}
        }
        else if(type.equals("poll")){try{JSONObject poll=new JSONObject(body);bubble.addView(text("📊 "+poll.optString("question"),16,ink));org.json.JSONArray opts=poll.getJSONArray("options");JSONObject votes=poll.optJSONObject("votes");if(votes==null)votes=new JSONObject();boolean alreadyVoted=votes.has(nickname);for(int i=0;i<opts.length();i++){final String choice=opts.getString(i);boolean selected=choice.equals(votes.optString(nickname));Button vote=button((selected?"✓ ":"◯ ")+choice);vote.setEnabled(!alreadyVoted);vote.setOnClickListener(v->{JSONObject event=packet("vote","");try{event.put("target",p.optString("id"));event.put("choice",choice);}catch(Exception e){}sendPacket(event);});bubble.addView(vote);}int total=votes.length();TextView count=text("تعداد رأی‌ها: "+total+" نفر",11,muted);bubble.addView(count);}catch(Exception e){}}
        else if(type.equals("location")){TextView loc=text("📍 موقعیت مکانی\n"+body,14,ink);bubble.addView(loc);}
        else bubble.addView(text(type.equals("deleted")?"این پیام حذف شد":body+(p.optBoolean("edited")?"  (ویرایش‌شده)":""),15,type.equals("deleted")?muted:ink));
        if(p.has("replyText")){String preview=p.optString("replyText","");if(preview.length()>120)preview=preview.substring(0,120)+"…";TextView reply=text("↪ پاسخ به: "+p.optString("replyFrom")+" · "+preview,11,muted);reply.setMaxLines(2);reply.setEllipsize(android.text.TextUtils.TruncateAt.END);reply.setPadding(0,4,0,4);bubble.addView(reply,0);}
        if(type.equals("poll")){try{JSONObject poll=new JSONObject(body);org.json.JSONArray opts=poll.getJSONArray("options");JSONObject votes=poll.optJSONObject("votes");if(votes==null)votes=new JSONObject();for(int i=0;i<opts.length();i++){String option=opts.getString(i);int count=0;java.util.Iterator<String> keys=votes.keys();while(keys.hasNext()){if(option.equals(votes.optString(keys.next())))count++;}TextView result=text("▰ "+option+"   ·   "+count+" رأی",12,accent);bubble.addView(result);}}catch(Exception e){}}
        org.json.JSONArray reactions=p.optJSONArray("reactions");if(reactions!=null&&reactions.length()>0){LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();for(int i=0;i<reactions.length();i++){JSONObject rx=reactions.optJSONObject(i);String em=rx==null?"❤️":rx.optString("emoji","❤️");counts.put(em,counts.containsKey(em)?counts.get(em)+1:1);}StringBuilder summary=new StringBuilder();for(String em:counts.keySet())summary.append(em).append(" ").append(counts.get(em)).append("   ");TextView chips=text(summary.toString(),12,accent);chips.setPadding(2,5,2,0);bubble.addView(chips);}
        TextView tm=text(p.optString("time"),10,muted);tm.setGravity(Gravity.LEFT);bubble.addView(tm);
        LinearLayout.LayoutParams avatarParams=new LinearLayout.LayoutParams(36,36);avatarParams.setMargins(4,0,4,0);row.addView(senderAvatar,avatarParams);row.addView(bubble,new LinearLayout.LayoutParams(-2,-2));messages.addView(row);bubble.setOnLongClickListener(v->{messageActions(p);return true;});scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    void pick(String mime){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,PICK_FILE);}
    void pick(int request,String mime){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,request);}
    @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null)return;try{if(req==PICK_SPACE_AVATAR){if(pendingSpacePhoto==null)return;android.net.Uri uri=data.getData();getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);android.graphics.Bitmap original=BitmapFactory.decodeStream(getContentResolver().openInputStream(uri));if(original==null)throw new Exception("تصویر قابل خواندن نیست");int side=160;android.graphics.Bitmap scaled=android.graphics.Bitmap.createScaledBitmap(original,side,side,true);ByteArrayOutputStream photoOut=new ByteArrayOutputStream();scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG,76,photoOut);String encoded=android.util.Base64.encodeToString(photoOut.toByteArray(),android.util.Base64.NO_WRAP);pendingSpacePhoto.put("avatar","data64:"+encoded);pendingSpacePhoto.put("avatar64",encoded);saveSpaces();publishSpace(pendingSpacePhoto);JSONObject updated=pendingSpacePhoto;pendingSpacePhoto=null;Toast.makeText(this,"عکس گروه/کانال ذخیره و همگام شد",Toast.LENGTH_SHORT).show();showSpaceDetail(updated);return;}if(req==PICK_PROFILE){getContentResolver().takePersistableUriPermission(data.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION);profilePhoto=data.getData().toString();android.graphics.Bitmap original=BitmapFactory.decodeStream(getContentResolver().openInputStream(data.getData()));if(original!=null){int side=128;android.graphics.Bitmap scaled=android.graphics.Bitmap.createScaledBitmap(original,side,side,true);ByteArrayOutputStream photoOut=new ByteArrayOutputStream();scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG,78,photoOut);profilePhotoData=android.util.Base64.encodeToString(photoOut.toByteArray(),android.util.Base64.NO_WRAP);}getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("profile_photo",profilePhoto).putString("profile_photo_data",profilePhotoData).apply();Toast.makeText(this,"عکس پروفایل ذخیره شد",Toast.LENGTH_SHORT).show();return;}if(req==PICK_WALLPAPER){getContentResolver().takePersistableUriPermission(data.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION);wallpaperUri=data.getData().toString();getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("wallpaper_uri",wallpaperUri).apply();applyWallpaper();return;}if(req==PICK_FILE||req==46){InputStream in=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n,total=0;while((n=in.read(buf))>0){total+=n;if(total>4*1024*1024)throw new Exception("فعلاً سقف فایل ۴ مگابایت است.");out.write(buf,0,n);}in.close();String body=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);if(req==46){JSONObject p=packet("sticker",body);p.put("name",fileName(data.getData()));sendPacket(p);}else{String mime=getContentResolver().getType(data.getData());String type=mime!=null&&mime.equals("image/gif")?"gif":mime!=null&&mime.startsWith("video/")?"video":"image";JSONObject p=packet(type,body);p.put("name",fileName(data.getData()));sendPacket(p);}}}catch(Exception e){addSystem("ارسال فایل ناموفق: "+e.getMessage());}}
    String fileName(android.net.Uri uri){try(android.database.Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception e){}return "فایل";}
    void emojiDialog(){String[] em={"😀","😂","🥲","😍","🔥","👍","❤️","😭","🤝","🎉","😎","💀","🚀","👏","🤔","🥳"};new android.app.AlertDialog.Builder(this).setTitle("استیکر و ایموجی").setItems(em,(d,w)->input.append(em[w])).show();}
    void createPoll(){
        LinearLayout box=new LinearLayout(this);box.setPadding(18,4,18,4);box.setOrientation(1);
        EditText q=new EditText(this);q.setHint("سؤال نظرسنجی");box.addView(q);
        ArrayList<EditText> fields=new ArrayList<>();
        for(int i=0;i<6;i++){EditText option=new EditText(this);option.setHint("گزینه "+(i+1));box.addView(option);fields.add(option);}
        new android.app.AlertDialog.Builder(this).setTitle("📊 ساخت نظرسنجی").setMessage("حداقل دو گزینه وارد کن. هر نفر یک رأی دارد.").setView(box).setPositiveButton("ارسال",(d,w)->{
            try{String question=q.getText().toString().trim();org.json.JSONArray opts=new org.json.JSONArray();for(EditText field:fields){String value=field.getText().toString().trim();if(!value.isEmpty()&&!containsOption(opts,value))opts.put(value);}if(question.isEmpty()||opts.length()<2){Toast.makeText(this,"سؤال و حداقل دو گزینه لازم است",Toast.LENGTH_SHORT).show();return;}JSONObject obj=new JSONObject();obj.put("question",question);obj.put("options",opts);obj.put("votes",new JSONObject());sendPacket(packet("poll",obj.toString()));}catch(Exception e){}
        }).setNegativeButton("لغو",null).show();
    }
    boolean containsOption(org.json.JSONArray options,String value){for(int i=0;i<options.length();i++)if(value.equalsIgnoreCase(options.optString(i)))return true;return false;}
    void shareLocation(){
        if(Build.VERSION.SDK_INT>=23&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},LOC_REQ);return;}
        try{LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);Location l=lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);if(l==null)l=lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);if(l==null){addSystem("موقعیت فعلی در دسترس نیست. GPS را روشن کنید.");return;}sendPacket(packet("location",String.format(Locale.US,"%.5f, %.5f",l.getLatitude(),l.getLongitude())));}catch(Exception e){addSystem("دسترسی به موقعیت ممکن نشد.");}
    }
    void searchDialog(){EditText q=new EditText(this);q.setHint("جست‌وجو در پیام‌های همین دستگاه");new android.app.AlertDialog.Builder(this).setTitle("جست‌وجوی گفتگو").setView(q).setPositiveButton("بگرد",(d,w)->{String term=q.getText().toString().toLowerCase();messages.removeAllViews();for(JSONObject p:history){String b=p.optString("body");if(b.toLowerCase().contains(term))renderWithoutHistory(p);}}).setNegativeButton("لغو",null).show();}
    void renderWithoutHistory(JSONObject p){int n=history.size();render(p);while(history.size()>n)history.remove(history.size()-1);}
    void optionsDialog(){String[] opts={"پروفایل و ورود نمایشی","افزودن مخاطب با شناسه","ساخت گروه","ساخت کانال","نمایش گروه‌ها و کانال‌ها","انتخاب پس‌زمینه","حذف پس‌زمینه","تغییر تم روشن/تاریک","نمایش IP و وضعیت اتصال","تعویض نام نمایشی","اتصال یا میزبانی اتاق جدید","🔖 پیام‌های نشان‌شده"};new android.app.AlertDialog.Builder(this).setTitle("تنظیمات LanWave").setItems(opts,(d,w)->{if(w==0)profileDialog();if(w==1)addContactDialog();if(w==2)createSpace(false);if(w==3)createSpace(true);if(w==4)showSpacesDialog();if(w==5)pick(PICK_WALLPAPER,"image/*");if(w==6){wallpaperUri="";getSharedPreferences("lanwave",MODE_PRIVATE).edit().remove("wallpaper_uri").apply();applyWallpaper();}if(w==7)toggleTheme();if(w==8)new android.app.AlertDialog.Builder(this).setMessage("IP: "+localIp()+"\\n"+(hosting?"میزبان":connected?"متصل":"آفلاین")).setPositiveButton("باشه",null).show();if(w==9)nameDialog();if(w==10)showConnectDialog();if(w==11)showBookmarks();}).show();}
    void pickSticker(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,46);}
    void profileDialog(){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(18,4,18,4);TextView id=text("شناسهٔ اختصاصی: #"+profileId,15,accent);box.addView(id);EditText name=new EditText(this);name.setHint("نام نمایشی");name.setText(nickname);box.addView(name);Button photo=button("انتخاب عکس پروفایل");photo.setOnClickListener(v->pick(PICK_PROFILE,"image/*"));box.addView(photo);new android.app.AlertDialog.Builder(this).setTitle("ورود نمایشی به پروفایل").setMessage("بدون رمز و سرور؛ نام و شناسه روی همین دستگاه ذخیره می‌شوند.").setView(box).setPositiveButton("ذخیره",(d,w)->{nickname=name.getText().toString().trim();if(nickname.isEmpty())nickname="کاربر";getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("nickname",nickname).apply();Toast.makeText(this,"پروفایل ذخیره شد · #"+profileId,Toast.LENGTH_LONG).show();}).setNegativeButton("بستن",null).show();}
    void createSpace(boolean channel){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(18,4,18,4);EditText name=new EditText(this);name.setHint(channel?"نام کانال":"نام گروه");box.addView(name);EditText about=new EditText(this);about.setHint("توضیحات");box.addView(about);new android.app.AlertDialog.Builder(this).setTitle(channel?"ساخت کانال":"ساخت گروه").setView(box).setPositiveButton("ساخت",(d,w)->{String n=name.getText().toString().trim();if(n.isEmpty())return;try{JSONObject s=new JSONObject();s.put("id",UUID.randomUUID().toString());s.put("name",n);s.put("about",about.getText().toString());s.put("type",channel?"channel":"group");s.put("owner",profileId);s.put("members",new org.json.JSONArray());savedSpaces.put(s);saveSpaces();publishSpace(s);Toast.makeText(this,connected||hosting?"ساخته شد و برای گوشی‌های متصل فرستاده شد":"ذخیره شد؛ هنگام اتصال بعدی از میزبان دریافت می‌شود",Toast.LENGTH_LONG).show();showSpaceDetail(s);}catch(Exception ignored){}}).setNegativeButton("لغو",null).show();}
    void showSpacesDialog(){
        if(savedSpaces.length()==0){new android.app.AlertDialog.Builder(this).setTitle("فضاهای من").setMessage("هنوز گروه یا کانالی نساختی.").setPositiveButton("باشه",null).show();return;}
        String[] labels=new String[savedSpaces.length()];
        for(int i=0;i<savedSpaces.length();i++){JSONObject s=savedSpaces.optJSONObject(i);labels[i]=(s!=null&&s.optString("type").equals("channel")?"📢 ":"👥 ")+(s==null?"فضا":s.optString("name"));}
        new android.app.AlertDialog.Builder(this).setTitle("گروه‌ها و کانال‌های من").setItems(labels,(d,w)->showSpaceDetail(savedSpaces.optJSONObject(w))).setNegativeButton("بستن",null).show();
    }
    void saveSpaces(){getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("spaces",savedSpaces.toString()).apply();if(root!=null&&messages==null)showHomeTab(selectedHomeTab);}
    void publishSpace(JSONObject s){try{sendPacket(packet("space_update",s.toString()));}catch(Exception ignored){}}
    void upsertSpace(JSONObject incoming){
        String id=incoming.optString("id");if(id.isEmpty())return;
        try{
            for(int i=0;i<savedSpaces.length();i++){
                JSONObject old=savedSpaces.optJSONObject(i);
                if(old!=null&&id.equals(old.optString("id"))){
                    savedSpaces.put(i,incoming);
                    saveSpaces();
                    return;
                }
            }
            savedSpaces.put(incoming);
            saveSpaces();
        }catch(org.json.JSONException e){
            android.util.Log.e("LanWave","Could not update synced space",e);
        }
    }
    void mergeSpaces(org.json.JSONArray incoming){for(int i=0;i<incoming.length();i++){JSONObject item=incoming.optJSONObject(i);if(item!=null)upsertSpace(item);}saveSpaces();}
    void showSpaceDetail(JSONObject s){
        if(s==null)return;
        org.json.JSONArray members=s.optJSONArray("members");if(members==null)members=new org.json.JSONArray();
        String kind=s.optString("type").equals("channel")?"کانال":"گروه";
        StringBuilder info=new StringBuilder();
        info.append("نام: ").append(s.optString("name")).append("\\nشناسه فضا: ").append(s.optString("id")).append("\\nنوع: ").append(kind).append("\\nسازنده: #").append(s.optString("owner")).append("\\nتعداد اعضای ثبت‌شده: ").append(members.length());
        info.append("\\n\\nپروفایل شما: ").append(nickname).append(" · #").append(profileId);
        info.append("\\nجلسه شبکه: ").append(hosting?"میزبان فعال · "+localIp()+":"+PORT:connected?"متصل به شبکه محلی":"جلسه‌ای فعال نیست");
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(8,8,8,8);View spaceAvatar=avatarView(s.optString("avatar",""),s.optString("type").equals("channel")?"📢":"👥",64);header.addView(spaceAvatar,new LinearLayout.LayoutParams(64,64));LinearLayout headerInfo=new LinearLayout(this);headerInfo.setOrientation(1);headerInfo.setPadding(12,0,0,0);TextView spaceName=text(s.optString("name"),18,ink);spaceName.setTypeface(null,Typeface.BOLD);headerInfo.addView(spaceName);Button changeAvatar=button("تغییر عکس");changeAvatar.setOnClickListener(v->{pendingSpacePhoto=s;pick(PICK_SPACE_AVATAR,"image/*");});headerInfo.addView(changeAvatar);header.addView(headerInfo);
        new android.app.AlertDialog.Builder(this).setTitle(s.optString("type").equals("channel")?"پروفایل کانال":"پروفایل گروه").setView(header)
          .setMessage(info.toString()).setPositiveButton("افزودن عضو",(d,w)->addSpaceMemberDialog(s))
          .setNeutralButton("فهرست اعضا",(d,w)->showSpaceMembers(s)).setNegativeButton("بستن",null).show();
    }
    void addSpaceMemberDialog(JSONObject s){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(18,4,18,4);
        EditText id=new EditText(this);id.setHint("شناسه عددی کاربر");id.setInputType(2);box.addView(id);
        EditText name=new EditText(this);name.setHint("نام عضو");box.addView(name);
        new android.app.AlertDialog.Builder(this).setTitle("افزودن عضو به "+s.optString("name"))
          .setMessage("شناسه و نام عضو ثبت می‌شود. برای عضویت واقعی، آن کاربر باید به همان جلسهٔ میزبان وصل شود.")
          .setView(box).setPositiveButton("ثبت عضو",(d,w)->{String number=id.getText().toString().trim(),label=name.getText().toString().trim();if(number.isEmpty()||label.isEmpty()){Toast.makeText(this,"شناسه و نام لازم است",Toast.LENGTH_SHORT).show();return;}
            try{org.json.JSONArray a=s.optJSONArray("members");if(a==null)a=new org.json.JSONArray();for(int i=0;i<a.length();i++){JSONObject existing=a.optJSONObject(i);if(existing!=null&&number.equals(existing.optString("id"))){Toast.makeText(this,"این عضو قبلاً ثبت شده",Toast.LENGTH_SHORT).show();return;}}
              JSONObject m=new JSONObject();m.put("id",number);m.put("name",label);a.put(m);s.put("members",a);saveSpaces();publishSpace(s);Toast.makeText(this,connected||hosting?"فهرست اعضا برای گوشی‌های متصل همگام شد":"عضو محلی ثبت شد؛ با اتصال بعدی همگام می‌شود",Toast.LENGTH_SHORT).show();showSpaceDetail(s);
            }catch(Exception e){Toast.makeText(this,"ذخیره عضو ناموفق بود",Toast.LENGTH_SHORT).show();}
          }).setNegativeButton("لغو",null).show();
    }
    void showSpaceMembers(JSONObject s){
        org.json.JSONArray a=s.optJSONArray("members");StringBuilder b=new StringBuilder("سازنده: ").append(nickname).append(" · #").append(s.optString("owner"));
        if(a!=null)for(int i=0;i<a.length();i++){JSONObject m=a.optJSONObject(i);if(m!=null)b.append("\\n").append("• ").append(m.optString("name")).append(" · #").append(m.optString("id"));}
        new android.app.AlertDialog.Builder(this).setTitle("اعضای "+s.optString("name")).setMessage(b.toString()).setPositiveButton("باشه",null).show();
    }
    void addContactDialog(){LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(18,4,18,4);EditText id=new EditText(this);id.setHint("شناسهٔ عددی مخاطب");id.setInputType(2);box.addView(id);EditText name=new EditText(this);name.setHint("نام ذخیره‌شده");box.addView(name);new android.app.AlertDialog.Builder(this).setTitle("افزودن مخاطب").setView(box).setPositiveButton("ذخیره",(d,w)->{String number=id.getText().toString().trim(),label=name.getText().toString().trim();if(number.isEmpty()||label.isEmpty())return;try{JSONObject p=new JSONObject();p.put("id",number);p.put("name",label);savedContacts.put(p);getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("contacts",savedContacts.toString()).apply();Toast.makeText(this,"مخاطب ذخیره شد",Toast.LENGTH_SHORT).show();}catch(Exception ignored){}}).setNegativeButton("لغو",null).show();}
    void applyWallpaper(){
        if(root==null)return;
        if(wallpaperUri==null||wallpaperUri.isEmpty()){root.setBackgroundColor(bg);if(messages!=null)messages.setBackgroundColor(bg);return;}
        try{
            android.net.Uri uri=android.net.Uri.parse(wallpaperUri);
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream stream=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(stream,null,bounds);}
            int sample=1;while(bounds.outWidth/sample>1440||bounds.outHeight/sample>2560)sample*=2;
            android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inSampleSize=sample;opts.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
            android.graphics.Bitmap bm;
            try(InputStream stream=getContentResolver().openInputStream(uri)){bm=BitmapFactory.decodeStream(stream,null,opts);}
            if(bm!=null){root.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),bm));if(messages!=null)messages.setBackgroundColor(Color.TRANSPARENT);}
            else{root.setBackgroundColor(bg);Toast.makeText(this,"تصویر پس‌زمینه قابل خواندن نیست",Toast.LENGTH_SHORT).show();}
        }catch(Exception e){root.setBackgroundColor(bg);if(messages!=null)messages.setBackgroundColor(bg);Toast.makeText(this,"پس‌زمینه در دسترس نیست؛ دوباره انتخابش کن",Toast.LENGTH_SHORT).show();}
    }
    void nameDialog(){EditText e=new EditText(this);e.setText(nickname);new android.app.AlertDialog.Builder(this).setTitle("نام نمایشی").setView(e).setPositiveButton("ذخیره",(d,w)->{nickname=e.getText().toString();getSharedPreferences("lanwave",MODE_PRIVATE).edit().putString("nickname",nickname).apply();}).setNegativeButton("لغو",null).show();}
    void toggleTheme(){dark=!dark;bg=dark?0xff17212b:0xfff2f5f9;card=dark?0xff202b36:Color.WHITE;ink=dark?0xfff5f5f5:0xff17212b;muted=dark?0xffaab7c4:0xff75818d;root.setBackgroundColor(bg);topBar.setBackgroundColor(card);composer.setBackgroundColor(card);attachPanel.setBackgroundColor(card);messages.setBackgroundColor(bg);input.setTextColor(ink);input.setHintTextColor(muted);for(int i=0;i<messages.getChildCount();i++)messages.getChildAt(i).invalidate();}
    @Override public void onBackPressed(){if(messages!=null&&root!=null){messages=null;buildHomeUi();}else{new android.app.AlertDialog.Builder(this).setTitle("خروج از LanWave؟").setMessage("می‌خواهی از برنامه خارج شوی؟").setPositiveButton("خروج",(d,w)->{try{if(server!=null)server.close();if(client!=null)client.close();for(Socket socket:peers)socket.close();}catch(Exception e){}finish();}).setNegativeButton("ماندن",null).show();}}
}