package ru.arduinfo.schoolwidget;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class RecognizeTileService extends TileService {
    @Override public void onClick(){
        super.onClick(); Tile t=getQsTile(); if(t!=null){t.setState(Tile.STATE_INACTIVE);t.updateTile();}
        Intent i=new Intent(this,RecognizeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivityAndCollapse(i);
    }
}
