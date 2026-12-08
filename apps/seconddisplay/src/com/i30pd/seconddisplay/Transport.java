package com.i30pd.seconddisplay;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** How the lines arrive: Bluetooth RFCOMM now (BtTransport); Wi-Fi or USB later implement the same. The screens see only
 *  lines (MainActivity.handle) and send commands through Link.out. */
public interface Transport {
    /** Blocks until a sender is connected (or close()). */
    Link open()throws IOException,InterruptedException;
    /** Stops a waiting open() and the link. */
    void close();
    /** One line for the status: what it waits on. */
    String waiting();

    final class Link implements Closeable {
        public final InputStream in;public final OutputStream out;public final String peer;private final Closeable c;
        public Link(InputStream in,OutputStream out,String peer,Closeable c){this.in=in;this.out=out;this.peer=peer;this.c=c;}
        /** One command line to the sender (Frame.ping / rec). */
        public void send(String line)throws IOException{byte[] b=(line+"\n").getBytes("UTF-8");synchronized(out){out.write(b);out.flush();}}
        public void close(){try{c.close();}catch(IOException e){/* gone */}}
    }
}
