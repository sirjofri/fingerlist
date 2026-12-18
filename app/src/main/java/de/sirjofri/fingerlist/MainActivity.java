package de.sirjofri.fingerlist;

import android.app.*;
import android.content.res.Configuration;
import android.os.*;
import android.widget.*;
import java.util.*;
import android.view.*;
import android.content.*;
import java.io.*;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.*;

public class MainActivity extends Activity 
{
	ListView fingerlistview;
	LinkedList<FingerEntry> fingerlist;
	FingerAdapter adapter;
	ReadWriter rw;
	MainActivity self;
	TextView hint;
	SwipeRefreshLayout swl;
	private int remaining;

	static void applyInsetsToMargin(ViewGroup.MarginLayoutParams mlp, Insets insets)
	{
		mlp.topMargin = Math.max(insets.top, mlp.topMargin);
		mlp.bottomMargin = Math.max(insets.bottom, mlp.bottomMargin);
		mlp.leftMargin += Math.max(insets.left, mlp.leftMargin);
		mlp.rightMargin += Math.max(insets.right, mlp.rightMargin);
	}
	
	@Override
	protected void onCreate(Bundle savedInstanceState)
	{
		super.onCreate(savedInstanceState);
		setContentView(R.layout.main);
		self = this;

		boolean isDarkMode = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
		WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
		insetsController.setAppearanceLightStatusBars(!isDarkMode);

		ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, windowInsets) -> {
			ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams)v.getLayoutParams();
			applyInsetsToMargin(mlp, windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()));
			applyInsetsToMargin(mlp, windowInsets.getInsets(WindowInsetsCompat.Type.ime()));
			applyInsetsToMargin(mlp, windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout()));
			return WindowInsetsCompat.CONSUMED;
		});

		ImageButton addButton = findViewById(R.id.addButton);
		addButton.setOnClickListener((view) -> manageItem(null));
		
		adapter = new FingerAdapter(this);
		rw = new ReadWriter(getApplicationContext(), this);
		fingerlist = rw.load();

		hint = findViewById(R.id.hint);
		fingerlistview = findViewById(R.id.fingerlist);
		adapter.setList(fingerlist);
		fingerlistview.setAdapter(adapter);
		fingerlistview.setEmptyView(hint);
		
		fingerlistview.setOnItemClickListener((parent, view, pos, id) -> manageItem(fingerlist.get(pos)));
		
		swl = findViewById(R.id.swipe);
		swl.setOnRefreshListener(this::reloadItems);
    }
	
	public void notifyDataChanged()
	{
		runOnUiThread(() -> {
            adapter.notifyDataSetChanged();
            remaining--;
            if (remaining <= 0)
                swl.setRefreshing(false);
        });
	}
	
	public void manageItem(final FingerEntry toReplace)
	{
		LayoutInflater inflater = getLayoutInflater();
		final View dview = inflater.inflate(R.layout.dialogmanage, null);
		AlertDialog.Builder builder = new AlertDialog.Builder(this);
		builder.setTitle(R.string.manageTitle)
			.setView(dview);
		if (toReplace != null)
			((EditText)dview.findViewById(R.id.entry)).setText(toReplace.getAddress());
		builder.setPositiveButton(R.string.save, (d, id) -> {
            EditText e = dview.findViewById(R.id.entry);
            if (toReplace != null)
                toReplace.setAddress(e.getText().toString());
            else
                fingerlist.add(new FingerEntry(e.getText().toString(), self));
            adapter.notifyDataSetChanged();
            rw.save(fingerlist);
            hint.setVisibility(fingerlist.isEmpty() ? View.VISIBLE : View.GONE);
        });
		builder.setNegativeButton(R.string.cancel, (d, id) -> d.cancel());
		if (toReplace != null)
			builder.setNeutralButton(R.string.delete, (d, id) -> {
                fingerlist.remove(toReplace);
                adapter.notifyDataSetChanged();
                rw.save(fingerlist);
                hint.setVisibility(fingerlist.isEmpty() ? View.VISIBLE : View.GONE);
            });
		AlertDialog dialog = builder.create();
		dialog.show();
	}
	
	public void reloadItems()
	{
		remaining = fingerlist.size();
		if (remaining < 1) {
			swl.setRefreshing(false);
			return;
		}
		swl.setRefreshing(true);
        for (FingerEntry fingerEntry : fingerlist)
			fingerEntry.load();
	}
}

class FingerAdapter extends BaseAdapter
{
	final Context context;
	List<FingerEntry> list;

	public FingerAdapter(Context c)
	{
		context = c;
	}
	
	public void setList(LinkedList<FingerEntry> ll)
	{
		list = ll;
	}
	
	@Override
	public long getItemId(int p1)
	{
		// TODO: Implement this method
		return 0;
	}

	@Override
	public Object getItem(int pos)
	{
		return list.get(pos);
	}

	@Override
	public View getView(int pos, View convertView, ViewGroup parent)
	{
		LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
		View viewRow = inflater.inflate(R.layout.fingerrow, parent, false);
		TextView label = viewRow.findViewById(R.id.label);
		TextView content = viewRow.findViewById(R.id.content);
		label.setText(list.get(pos).getAddress());
		content.setText(list.get(pos).content);
		return viewRow;
	}

	@Override
	public int getCount()
	{
		return list.size();
	}
}

class ReadWriter
{
	private final String filename = "fingerlist";
	private final Context context;
	final MainActivity activity;
	
	public ReadWriter(Context c, MainActivity a)
	{
		context = c;
		activity = a;
	}
	
	public byte[] fString(LinkedList<FingerEntry> ll)
	{
		Iterator<FingerEntry> i = ll.iterator();
		StringBuilder s = new StringBuilder();
		while (i.hasNext()) {
			s.append((i.next()).getAddress()).append("\n");
		}
		return s.toString().getBytes();
	}
	
	public void save(LinkedList<FingerEntry> list)
	{
		try{
			FileOutputStream fos = context.openFileOutput(filename, Context.MODE_PRIVATE);
			byte[] toSave = fString(list);
			fos.write(toSave);
			fos.close();
		} catch(Exception e){
			/* we can't ignore this */
			String msg = activity.getString(R.string.errNoSave) + ": " + e.getMessage();
			Toast.makeText(context, msg, Toast.LENGTH_LONG).show();
		}
	}
	
	public LinkedList<FingerEntry> load()
	{
		LinkedList<FingerEntry> ll = new LinkedList<FingerEntry>();
		try{
			FileInputStream fis = context.openFileInput(filename);
			Scanner sc = new Scanner(fis);
			sc.useDelimiter("\n");
			while(sc.hasNext()){
				ll.add(new FingerEntry(sc.next(), activity));
			}
			sc.close();
		} catch(FileNotFoundException e){
			/* it is likely safe to ignore it */
		}
		return ll;
	}
}
