package com.hayalos.launcher

/** Integer cells never overlap; absent or new apps are placed in the next empty cell. */
internal object DockSnapGridPolicy{
    const val MAX_COLUMNS=32
    data class Grid(val enabled:Boolean=false,val columns:Int=6,val placements:Map<String,Int> = emptyMap()){
        fun valid()=columns in 3..MAX_COLUMNS&&placements.size<=32&&placements.values.distinct().size==placements.size&&
            placements.all{(app,index)->app.matches(Regex("[A-Za-z0-9_.]{1,200}"))&&index in 0 until MAX_COLUMNS*3}
    }
    data class Layout(val columns:Int,val rows:Int,val cells:List<String?>){
        fun index(column:Int,row:Int)=column*rows+row
    }
    fun layout(grid:Grid,rows:Int,apps:List<String>):Layout?{
        if(!grid.valid()||rows !in 1..3||apps.size>32||apps.distinct().size!=apps.size||
            apps.any{!it.matches(Regex("[A-Za-z0-9_.]{1,200}"))})return null
        val active=grid.placements.filterKeys{it in apps}
        val columns=maxOf(grid.columns,(apps.size+rows-1)/rows,
            (active.values.maxOrNull()?.let{it/3+1}?:0)).coerceAtMost(MAX_COLUMNS)
        val slots=MutableList<String?>(columns*rows){null}
        active.forEach{(app,index)->val row=index%3;val column=index/3;if(row<rows&&column<columns)slots[column*rows+row]=app}
        apps.filterNot{it in slots}.forEach{app->
            val empty=slots.indexOf(null);if(empty<0)return null
            slots[empty]=app
        }
        return Layout(columns,rows,slots)
    }
    fun move(grid:Grid,rows:Int,apps:List<String>,app:String,target:Int):Grid?{
        val current=layout(grid,rows,apps)?:return null
        val old=current.cells.indexOf(app)
        if(old<0||target !in current.cells.indices)return null
        val cells=current.cells.toMutableList()
        val other=cells[target];cells[target]=app;cells[old]=other
        return grid.copy(columns=current.columns,placements=cells.mapIndexedNotNull{index,id->id?.let{it to ((index/rows)*3+index%rows)}}.toMap()).takeIf(Grid::valid)
    }
}
