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
            Notification.MessagingStyle style=Notification.MessagingStyle.extractMessagingStyleFromNotification(n);
            CharSequence title=b.getCharSequence(Notification.EXTRA_TITLE);
            if(style!=null&&!style.getMessages().isEmpty()){
                for(Notification.MessagingStyle.Message m:style.getMessages()){
                    CharSequence sender=m.getSender();
                    if(sender==null||m.getText()==null)continue;
                    String name=sender.toString();
                    CharSequence conversation=style.getConversationTitle();
                    if(conversation!=null&&!conversation.toString().isEmpty())name=conversation+" • "+name;
                    save(p,prefix,sbn.getKey(),name,m.getText().toString(),m.getTimestamp());
                }
                return;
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
