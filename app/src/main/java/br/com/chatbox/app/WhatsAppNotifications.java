package br.com.chatbox.app;

import android.app.Notification;
import android.content.SharedPreferences;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;

public class WhatsAppNotifications extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg=sbn.getPackageName();
        String prefix="com.whatsapp".equals(pkg)?"personal":"com.whatsapp.w4b".equals(pkg)?"business":null;
        if(prefix==null) return;
        SharedPreferences prefs=getSharedPreferences("chatbox_preview",MODE_PRIVATE);
        if(!prefs.getBoolean(prefix+"_enabled",false)||prefs.getString(prefix+"_number","").isEmpty()) return;
        Notification n=sbn.getNotification();
        if((n.flags & Notification.FLAG_GROUP_SUMMARY)!=0 || !Notification.CATEGORY_MESSAGE.equals(n.category)) return;
        Bundle b=n.extras;
        if(b==null)return;
        CharSequence sender=b.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence body=b.getCharSequence(Notification.EXTRA_TEXT);
        if(sender==null||body==null||body.length()==0)return;
        try{
            JSONArray old=new JSONArray(prefs.getString("received_messages","[]"));
            String id=sbn.getKey()+"|"+sbn.getPostTime()+"|"+body;
            for(int i=0;i<old.length();i++) if(id.equals(old.getJSONObject(i).optString("id")))return;
            JSONObject msg=new JSONObject();
            msg.put("id",id);msg.put("sender",sender.toString());msg.put("text",body.toString());
            msg.put("channel",prefix.equals("personal")?"WhatsApp normal":"WhatsApp Business");
            msg.put("time",sbn.getPostTime());
            JSONArray next=new JSONArray();
            for(int i=Math.max(0,old.length()-199);i<old.length();i++)next.put(old.getJSONObject(i));
            next.put(msg);
            prefs.edit().putString("received_messages",next.toString()).apply();
        }catch(Exception ignored){}
    }
}
