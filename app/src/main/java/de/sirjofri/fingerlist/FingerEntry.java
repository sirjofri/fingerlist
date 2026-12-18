package de.sirjofri.fingerlist;

import androidx.annotation.NonNull;

import java.net.*;
import java.io.*;

public class FingerEntry
{
	private String address;
	String content;
	final FingerAdapter adapter;
	final MainActivity activity;
	
	public FingerEntry(String address, FingerAdapter a, MainActivity ac)
	{
		this.address = address;
		this.content = "";
		this.adapter = a;
		this.activity = ac;
		load();
	}
	
	public void setAddress(String a)
	{
		address = a;
		load();
	}
	public String getAddress()
	{
		return address;
	}

	@NonNull
    @Override
	public String toString()
	{
		return address + ": " + content;
	}
	
	public void load()
	{
		Thread t = new Thread() {
			@Override
			public void run()
			{
				content = activity.getString(R.string.loadingProgress);
				activity.notifyDataChanged();
				try{
					String[] parts = address.split("@");
					String hostpart;
					String req;
					String host;
					int port;
					if (parts.length == 1) { // whois
						req = "";
						hostpart = parts[0];
					} else if (parts.length == 2) { // user
						req = parts[0];
						hostpart = parts[1];
					} else {
						throw new Exception("Invalid string");
					}
					parts = hostpart.split(":");
					if (parts.length == 1) {
						port = 79;
						host = parts[0];
					} else if (parts.length == 2) {
						port = Integer.parseInt(parts[1]);
						host = parts[0];
					} else {
						throw new Exception("Invalid string");
					}
					
					Socket sock = new Socket(host, port);
					PrintWriter out = new PrintWriter(sock.getOutputStream(), true);
					BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream()));
					out.print(req + "\r\n"); // explicit CRLF
					out.flush();
					content = "";
					StringBuilder str = new StringBuilder();
					String line;
					while ((line = in.readLine()) != null)
						str.append(line);
					content = str.toString();
					sock.close();
				} catch(UnknownHostException e)
				{
					content = activity.getString(R.string.errhostnotfound) + ": " + e.getMessage();
				} catch(IOException e)
				{
					content = activity.getString(R.string.errnoreadwrite) + ": " + e.getMessage();
				} catch(Exception e)
				{
					content = activity.getString(R.string.errgeneric) + ": " + e.getMessage();
				}
				activity.notifyDataChanged();
			}
		};
		t.start();
	}
}
