package in.quietdrive.home;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static in.quietdrive.home.Dashboard.*;

/** Reads Android's local providers only. The stereo's own Bluetooth app may keep separate records. */
final class PhoneBook {
    static final int CONTACTS=0, RECENTS=1, DIAL=2;
    private static final int MAX_CALLS=100;
    private final HomeActivity host;
    private final int mode;
    private final Runnable openStock;
    private final LinearLayout root;
    private final String permission;
    private boolean requested, active, granted;
    private CancellationSignal query;

    PhoneBook(HomeActivity host, int mode, Runnable openStock) {
        this.host=host;
        this.mode=mode;
        this.openStock=openStock;
        permission=mode==CONTACTS?Manifest.permission.READ_CONTACTS:Manifest.permission.READ_CALL_LOG;
        root=box(true);
        root.setSaveEnabled(false);
        if(Build.VERSION.SDK_INT>=26)
            root.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        if(Build.VERSION.SDK_INT>=30)
            root.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        root.setFocusableInTouchMode(true);
        root.setBackgroundColor(host.palette.base);
    }
    View view(){return root;}

    void resume() {
        boolean allowed=mode==DIAL||host.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;
        if(active&&allowed==granted)return;
        stop();
        active=true;
        granted=allowed;
        if(mode==DIAL){pad();return;}
        if(!allowed){prompt();return;}
        root.addView(text(mode==CONTACTS?"Reading contacts…":"Reading recent calls…",20,host.palette.muted),-1,-2);
        CancellationSignal job=new CancellationSignal();
        query=job;
        new Thread(()->{
            List<Entry> result;
            try{result=read(job);}
            catch(RuntimeException problem){result=null;} // Missing providers and restricted call logs are common.
            if(job.isCanceled())return;
            final List<Entry> entries=result;
            host.runOnUiThread(()->{
                if(job!=query||!active||host.isDestroyed()||host.isFinishing())return;
                query=null;
                if(host.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED){resume();return;}
                root.removeAllViews();
                if(entries==null||entries.isEmpty())unavailable(entries==null);
                else show(entries);
            });
        },"QuietDrive-provider").start();
    }
    void stop() {
        active=false;
        CancellationSignal old=query;
        query=null;
        if(old!=null)old.cancel();
        root.removeAllViews();
    }
    private int px(float s){return host.px(s);}
    private LinearLayout box(boolean column) {
        LinearLayout v=new LinearLayout(host);
        v.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    private TextView text(String value,int size,int color) {
        TextView v=new TextView(host);
        v.setText(value);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        v.setTypeface(host.body);
        v.setGravity(Gravity.CENTER);
        v.setIncludeFontPadding(false);
        v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    private Button button(String label,Runnable task) {
        Button v=host.button(label,task);
        v.setGravity(Gravity.CENTER);
        v.setPadding(px(6),0,px(6),0);
        return v;
    }
    private void add(LinearLayout group,View v,float weight) {
        boolean column=group.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(column?-1:0,column?0:-1,weight);
        int gap=px(4);
        lp.setMargins(gap,gap,gap,gap);
        group.addView(v,lp);
    }

    private void prompt() {
        boolean contacts=mode==CONTACTS;
        boolean settings=requested&&!host.shouldShowRequestPermissionRationale(permission);
        String subject=contacts?"contacts":"call log";
        String title=requested?(contacts?"Contacts access is off":"Call log access is off")
                :(contacts?"Find someone to call":"See your recent calls");
        String explanation=contacts?"Show names and numbers available on this stereo."
                :"Show the last 100 calls available on this stereo.";
        String action=settings?"App permissions":"Allow "+subject;
        notice(title,explanation+"\nAccess is optional. Quiet Drive saves no records.",action,()->{
            try {
                if(settings) {
                    host.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package",host.getPackageName(),null)));
                } else {
                    requested=true;
                    active=false; // The callback may arrive without an intervening stop.
                    host.requestPermissions(new String[]{permission},5400+mode);
                }
            } catch(RuntimeException e){active=true;unavailable(true);}
        });
    }
    private void unavailable(boolean missing) {
        String subject=mode==CONTACTS?"contacts":"recent calls";
        notice(missing?"Can’t read "+subject:"No "+subject+" here",
                "Android may not share the stereo’s lists.\nOpen Bluetooth to view or sync them there.",
                "Refresh",()->{stop();resume();});
    }
    private void notice(String title,String detail,String action,Runnable run) {
        root.removeAllViews();
        TextView heading=text(title,32,host.palette.ink);
        heading.setTypeface(host.headline);
        root.addView(heading,-1,px(54));
        TextView description=text(detail,17,host.palette.muted);
        description.setSingleLine(false);
        description.setMaxLines(4);
        description.setLineSpacing(px(4),1);
        root.addView(description,-1,px(98));
        LinearLayout choices=box(false);
        Button first=button(action,run);
        first.setTextColor(host.palette.accent);
        add(choices,first,1);
        add(choices,button("Open Bluetooth",openStock),1);
        root.addView(choices,-1,px(70));
    }

    private static final class Entry {
        final String name, number, stamp, searchName, digits;
        final int type;
        Entry(String name,String number,String stamp,int type) {
            this.name=name==null?"":name.trim();
            this.number=number==null?"":number.trim();
            this.stamp=stamp;
            this.type=type;
            // Prepare the search fields off the UI thread, only for the lifetime of this view.
            searchName=this.name.toLowerCase(Locale.ROOT);
            digits=normalize(this.number);
        }
    }
    private List<Entry> read(CancellationSignal cancel) {
        boolean contacts=mode==CONTACTS;
        String[] fields=contacts?new String[]{Phone.DISPLAY_NAME,Phone.NUMBER}
                :new String[]{Calls.CACHED_NAME,Calls.NUMBER,Calls.TYPE,Calls.DATE,Calls.NUMBER_PRESENTATION};
        Uri uri=contacts?Phone.CONTENT_URI:Calls.CONTENT_URI;
        String sort=contacts?Phone.DISPLAY_NAME+" ASC":Calls.DATE+" DESC";
        List<Entry> rows=new ArrayList<>();
        try(Cursor c=host.getContentResolver().query(uri,fields,null,null,sort,cancel)) {
            if(c==null)return null;
            java.text.DateFormat clock=DateFormat.getTimeFormat(host);
            SimpleDateFormat day=new SimpleDateFormat("d MMM",Locale.getDefault());
            while(!cancel.isCanceled()&&(contacts||rows.size()<MAX_CALLS)&&c.moveToNext()) {
                String name=c.getString(0), number=c.getString(1);
                if(contacts) {
                    if(TextUtils.isEmpty(number))continue;
                    Entry item=new Entry(name,number,"",0);
                    if(!rows.isEmpty()) {
                        Entry last=rows.get(rows.size()-1);
                        if(!item.digits.isEmpty()&&last.searchName.equals(item.searchName)
                                &&last.digits.equals(item.digits))continue;
                    }
                    rows.add(item);
                } else {
                    if(c.getInt(4)!=Calls.PRESENTATION_ALLOWED||TextUtils.isEmpty(number)
                            ||number.startsWith("-")){name="Private number";number="";}
                    Date time=new Date(c.getLong(3));
                    rows.add(new Entry(name,number,day.format(time)+"  "+clock.format(time),c.getInt(2)));
                }
            }
        }
        return rows;
    }

    private void show(List<Entry> entries) {
        LinearLayout tools=box(false);
        root.addView(tools,-1,px(65));
        ListView list=new ListView(host);
        list.setDivider(null);
        list.setDividerHeight(px(6));
        list.setSelector(android.R.color.transparent);
        TextView empty=text(mode==CONTACTS?"No matching contacts":"No calls in this filter",19,host.palette.muted);
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        list.setEmptyView(empty);
        Rows adapter=new Rows(entries);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p,v,i,id)->dial(adapter.getItem(i).number));
        if(mode==CONTACTS) {
            EditText field=new EditText(host);
            field.setTypeface(host.body);
            field.setHint("Search name or number");
            field.setHintTextColor(host.palette.muted);
            field.setTextColor(host.palette.ink);
            field.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(18));
            field.setBackground(host.surface());
            field.setPadding(px(16),0,px(10),0);
            field.setSingleLine();
            field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            field.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    |EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            field.setSaveEnabled(false);
            field.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s,int p,int n,int a){}
                public void onTextChanged(CharSequence s,int p,int b,int n){}
                public void afterTextChanged(Editable s){adapter.filter(s.toString(),0);list.setSelection(0);}
            });
            root.requestFocus();
            add(tools,field,3);
            add(tools,button("Clear",()->field.setText("")),.7f);
        } else {
            int[] types={0,Calls.MISSED_TYPE,Calls.INCOMING_TYPE,Calls.OUTGOING_TYPE};
            String[] labels={"All","Missed","Incoming","Outgoing"};
            Button[] buttons=new Button[types.length];
            for(int i=0;i<types.length;i++) {
                int which=i;
                Button filter=button(labels[i],()->{
                    for(int j=0;j<buttons.length;j++)mark(buttons[j],which==j);
                    adapter.filter("",types[which]);
                    list.setSelection(0);
                });
                buttons[i]=filter;
                mark(filter,i==0);
                add(tools,filter,i==0?.6f:1f);
            }
        }
        add(tools,button("Bluetooth",openStock),1.12f);
    }
    private void mark(Button b,boolean on){b.setSelected(on);b.setTextColor(on?host.palette.accent:host.palette.ink);}
    private static String kind(int type) {
        switch(type){
            case Calls.MISSED_TYPE:return "Missed";
            case Calls.INCOMING_TYPE:return "Incoming";
            case Calls.OUTGOING_TYPE:return "Outgoing";
            case Calls.REJECTED_TYPE:return "Declined";
            case Calls.BLOCKED_TYPE:return "Blocked";
            case Calls.VOICEMAIL_TYPE:return "Voicemail";
            default:return "Call";
        }
    }
    private final class Rows extends BaseAdapter {
        final List<Entry> all;
        List<Entry> shown;
        Rows(List<Entry> entries){all=shown=entries;}
        void filter(String raw,int type) {
            String search=raw.trim().toLowerCase(Locale.ROOT);
            String digits=normalize(search);
            shown=new ArrayList<>();
            for(Entry e:all) {
                if(type!=0&&e.type!=type)continue;
                if(search.isEmpty()||e.searchName.contains(search)
                        ||(!digits.isEmpty()&&e.digits.contains(digits)))shown.add(e);
            }
            notifyDataSetChanged();
        }
        public int getCount(){return shown.size();}
        public Entry getItem(int pos){return shown.get(pos);}
        public long getItemId(int pos){return pos;}
        public boolean areAllItemsEnabled(){return false;}
        public boolean isEnabled(int pos){return !getItem(pos).number.isEmpty();}
        public View getView(int pos,View old,ViewGroup parent){
            Row row=old==null?new Row():(Row)old;
            row.bind(getItem(pos));
            return row;
        }
    }

    private final class Row extends LinearLayout {
        final TextView badge,primary,secondary,stamp;
        Row() {
            super(host);
            setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(14),px(10),px(16),px(10));
            setBackground(host.surface());
            badge=text("",22,host.palette.accent);
            badge.setTypeface(host.headline);
            GradientDrawable dot=new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);dot.setColor(host.palette.active);
            badge.setBackground(dot);addView(badge,px(45),px(45));
            LinearLayout info=box(true);info.setPadding(px(14),0,px(8),0);
            primary=text("",19,host.palette.ink);secondary=text("",15,host.palette.muted);
            primary.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            secondary.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            info.addView(primary,-1,px(27));info.addView(secondary,-1,px(23));
            addView(info,new LinearLayout.LayoutParams(0,-2,1));
            stamp=text("",15,host.palette.muted);
            addView(stamp,-2,-2);
        }
        void bind(Entry e) {
            String title=e.name.isEmpty()?e.number:e.name;
            badge.setText(e.name.isEmpty()?"#":e.name.substring(0,e.name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT));
            primary.setText(title);
            String number=e.name.isEmpty()?"":e.number;
            secondary.setText(mode==CONTACTS?(number.isEmpty()?"Phone":number)
                    :kind(e.type)+(number.isEmpty()?"":"   ·   "+number));
            secondary.setTextColor(e.type==Calls.MISSED_TYPE?host.palette.accent:host.palette.muted);
            stamp.setText(e.stamp);
        }
    }

    private static String normalize(String value) {
        StringBuilder result=new StringBuilder();
        for(int i=0;i<value.length();i++) {
            char c=value.charAt(i);
            int digit=Character.digit(c,10);
            if(digit>=0)result.append(digit);
            else if(c=='*'||c=='#'||(c=='+'&&result.length()==0))result.append(c);
            else if(!Character.isWhitespace(c)&&"()-.\u00a0".indexOf(c)<0)return "";
        }
        return result.toString();
    }
    private void dial(String raw) {
        String number=normalize(raw);
        if(number.isEmpty()||number.equals("+")) {
            Toast.makeText(host,"Enter a phone number.",Toast.LENGTH_SHORT).show();return;
        }
        try{host.startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null)));}
        catch(RuntimeException unsupported) {
            Toast.makeText(host,"No Android dialer. Enter the number in Stereo Bluetooth.",Toast.LENGTH_LONG).show();
            openStock.run();
        }
    }
    private void pad() {
        boolean wide=host.getResources().getConfiguration().orientation==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout layout=box(!wide);
        root.addView(layout,-1,-1);
        LinearLayout actions=box(true), keys=box(true);
        add(layout,actions,wide?1:.88f);
        add(layout,keys,wide?1:1.45f);
        TextView number=text("",34,host.palette.ink);
        number.setTypeface(host.headline);
        number.setHint("Enter number");
        number.setHintTextColor(host.palette.muted);
        number.setEllipsize(TextUtils.TruncateAt.START);
        number.setSaveEnabled(false);
        add(actions,number,1.42f);
        LinearLayout edit=box(false);
        add(edit,button("Delete",()->{
            CharSequence value=number.getText();
            if(value.length()>0)number.setText(value.subSequence(0,value.length()-1));
        }),1);
        add(edit,button("Clear",()->number.setText("")),1);
        add(actions,edit,1);
        Button dial=button("Continue to dialer",()->dial(number.getText().toString()));
        dial.setTextColor(host.palette.accent);
        add(actions,dial,1.1f);
        add(actions,button("Open Bluetooth",openStock),1);
        String symbols="123456789*0#";
        for(int i=0;i<4;i++){
            LinearLayout row=box(false);
            add(keys,row,1);
            for(int j=0;j<3;j++) {
                String digit=symbols.substring(i*3+j,i*3+j+1);
                Button key=button(digit,()->{if(number.length()<36)number.append(digit);});
                key.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(26));
                if(digit.equals("0")) {
                    key.setText("0  +");
                    key.setContentDescription("0, hold for plus");
                    key.setOnLongClickListener(v->{if(number.length()==0)number.setText("+");return true;});
                }
                add(row,key,1);
            }
        }
    }
}
