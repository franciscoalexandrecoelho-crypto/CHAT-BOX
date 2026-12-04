package br.com.chatbox.app;
import android.app.Notification;
import android.content.SharedPreferences;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;

public class WhatsAppNotifications extends NotificationListenerService {
    private SharedPreferences prefs(){return getSharedPreferences("chatbox_preview",MODE_PRIVATE);}
    @Override public void onListenerConnected(){super.onListenerConnected();prefs().edit().putLong("listener_connected_at",System.currentTimeMillis()).putBoolean("listener_connected",true).apply();}
    @Override public void onListenerDisconnected(){prefs().edit().putBoolean("listener_connected",false).apply();super.onListenerDisconnected();}
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        String pkg=sbn.getPackageName();
        String prefix="com.whatsapp".equals(pkg)?"personal":"com.whatsapp.w4b".equals(pkg)?"business":null;
        if(prefix==null)return;
        SharedPreferences p=prefs();
        if(!p.getBoolean(prefix+"_enabled",false)||p.getString(prefix+"_number","").isEmpty())return;
        p.edit().putLong("last_whatsapp_notification",System.currentTimeMillis()).apply();
        Notification n=sbn.getNotification();
        if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        Bundle b=n.extras;
        if(b==null)return;
        try {
            CharSequence title=b.getCharSequence(Notification.EXTRA_TITLE);
            android.os.Parcelable[] raw=b.getParcelableArray(Notification.EXTRA_MESSAGES);
            if(raw!=null&&raw.length>0){
                boolean captured=false;
                CharSequence conversation=b.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
                for(android.os.Parcelable entry:raw){
                    if(!(entry instanceof Bundle))continue;
                    Bundle msg=(Bundle)entry;
                    CharSequence body=msg.getCharSequence("text");
                    CharSequence sender=msg.getCharSequence("sender");
                    if(android.os.Build.VERSION.SDK_INT>=28){
                        android.app.Person person=msg.getParcelable("sender_person");
                        if(person!=null&&person.getName()!=null)sender=person.getName();
                    }
                    if(sender==null||body==null||body.length()==0)continue;
                    String name=sender.toString();
                    if(conversation!=null&&conversation.length()>0)name=conversation+" • "+name;
                    save(p,prefix,sbn.getKey(),name,body.toString(),msg.getLong("time",sbn.getPostTime()));
                    captured=true;
                }
                if(captured)return;
            }
            if(!Notification.CATEGORY_MESSAGE.equals(n.category)&&!b.containsKey(Notification.EXTRA_CONVERSATION_TITLE))return;
            CharSequence body=b.getCharSequence(Notification.EXTRA_TEXT);
            if(body==null||body.length()==0)body=b.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if(title!=null&&body!=null&&body.length()>0)save(p,prefix,sbn.getKey(),title.toString(),body.toString(),sbn.getPostTime());
        }catch(Exception e){p.edit().putString("listener_error","Não foi possível interpretar a notificação").apply();}
    }
    private void save(SharedPreferences p,String prefix,String key,String sender,String body,long time)throws Exception{
        if(body.trim().isEmpty()||sender.trim().isEmpty())return;
        JSONArray old=new JSONArray(p.getString("received_messages","[]"));
        String id=key+"|"+time+"|"+sender+"|"+body;
        for(int i=0;i<old.length();i++)if(id.equals(old.getJSONObject(i).optString("id")))return;
        JSONObject m=new JSONObject();m.put("id",id);m.put("sender",sender);m.put("text",body);m.put("channel",prefix.equals("personal")?"WhatsApp normal":"WhatsApp Business");m.put("time",time);
        JSONArray next=new JSONArray();for(int i=Math.max(0,old.length()-199);i<old.length();i++)next.put(old.getJSONObject(i));next.put(m);
        p.edit().putString("received_messages",next.toString()).putLong("last_message_saved",System.currentTimeMillis()).remove("listener_error").apply();
    }
}
