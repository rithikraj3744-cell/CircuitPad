using System;
using System.Runtime.InteropServices;
public sealed class CircuitMsi : IDisposable {
    const string M="msi.dll";
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiOpenDatabase(string f,IntPtr mode,out uint db);
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiDatabaseOpenView(uint db,string q,out uint v);
    [DllImport(M)] static extern uint MsiViewExecute(uint v,uint record);
    [DllImport(M)] static extern uint MsiCreateRecord(uint fields);
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiRecordSetString(uint record,uint field,string value);
    [DllImport(M)] static extern uint MsiRecordSetInteger(uint record,uint field,int value);
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiRecordSetStream(uint record,uint field,string file);
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiGetSummaryInformation(uint db,string file,uint count,out uint summary);
    [DllImport(M,CharSet=CharSet.Unicode)] static extern uint MsiSummaryInfoSetProperty(uint summary,uint property,uint dataType,int n,IntPtr ft,string text);
    [DllImport(M)] static extern uint MsiSummaryInfoPersist(uint summary);
    [DllImport(M)] static extern uint MsiDatabaseCommit(uint db);
    [DllImport(M)] static extern uint MsiCloseHandle(uint h);
    uint db,summary;
    static void Check(uint error,string step){if(error!=0)throw new Exception("Windows Installer error "+error+" at "+step);}
    public CircuitMsi(string file){Check(MsiOpenDatabase(file,new IntPtr(3),out db),"creating database");}
    void Execute(string q,uint row){
        uint view;
        Check(MsiDatabaseOpenView(db,q,out view),q);
        try{Check(MsiViewExecute(view,row),q);}finally{MsiCloseHandle(view);}
    }
    public void Sql(string q){Execute(q,0);}
    public void Insert(string q,object[] vals){
        uint row=MsiCreateRecord((uint)vals.Length);
        if(row==0)throw new Exception("Could not allocate record");
        try{
            for(int i=0;i<vals.Length;i++){
                if(vals[i]==null)continue;
                uint f=(uint)i+1;
                Check(vals[i] is int?MsiRecordSetInteger(row,f,(int)vals[i]):MsiRecordSetString(row,f,(string)vals[i]),"binding field "+f);
            }
            Execute(q,row);
        }finally{MsiCloseHandle(row);}
    }
    public void AddIcon(string file){AddStream("Icon","RaceDash.ico",file);}
    public void AddCabinet(string file){AddStream("_Streams","payload.cab",file);}
    void AddStream(string table,string name,string file){
        uint row=MsiCreateRecord(2);
        if(row==0)throw new Exception("Could not allocate cabinet record");
        try{
            Check(MsiRecordSetString(row,1,name),"adding cabinet name");
            Check(MsiRecordSetStream(row,2,file),"adding cabinet");
            string b=((char)96).ToString();
            Execute("INSERT INTO "+b+table+b+" ("+b+"Name"+b+", "+b+"Data"+b+") VALUES (?, ?)",row);
        }finally{MsiCloseHandle(row);}
    }
    public void Property(uint name,object value){
        if(summary==0)Check(MsiGetSummaryInformation(db,null,20,out summary),"opening summary");
        Check(MsiSummaryInfoSetProperty(summary,name,value is int?3u:30u,value is int?(int)value:0,IntPtr.Zero,value as string),"summary property "+name);
    }
    public void Save(){if(summary!=0)Check(MsiSummaryInfoPersist(summary),"saving summary");Check(MsiDatabaseCommit(db),"saving database");}
    public void Dispose(){if(summary!=0){MsiCloseHandle(summary);summary=0;}if(db!=0){MsiCloseHandle(db);db=0;}}
}