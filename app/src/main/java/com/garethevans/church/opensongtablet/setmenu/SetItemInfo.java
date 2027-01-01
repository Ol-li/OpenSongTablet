package com.garethevans.church.opensongtablet.setmenu;

import androidx.annotation.Keep;

@Keep
public class SetItemInfo {
    public String songtitle="";                 // The title (name) of the song - requires loading/database
    public String songfilename="";              // The filename - saved in the set entry
    public String songfolder="";                // The folder
    public String songfoldernice="";            // Replacing ../ with **Variations (translated), etc.
    public String songicon="";                  // Which type of icon based on the filetype
    public int songitem=-1;                     // Numbered position in the set
    public String songkey="";                   // The key of the song
    public String songdbkey="";                 // The song key stored in the database
    public String songcapo="";                  // The capo shown for this set item
    public String songprefcapo="";              // Optional capo chosen for this set item
    public String songforsetwork="";            // The code for the song in the set preference
    public String uuid="";                      // The song uuid
    public void setItem(String songfolder, String songfilename, String songtitle, String songkey,
                        int songitem, String songforsetwork, String songicon, String uuid) {
        this.songfolder = songfolder;
        this.songfoldernice = songfolder;
        this.songfilename = songfilename;
        this.songtitle = songtitle;
        this.songkey = songkey;
        this.songforsetwork = songforsetwork;
        this.songitem = songitem;
        this.songicon = songicon;
        this.uuid = uuid;
    }
    public void setCapo(String capo) {
        if (capo==null) {
            songcapo = "";
        } else {
            songcapo = capo;
        }
    }
}