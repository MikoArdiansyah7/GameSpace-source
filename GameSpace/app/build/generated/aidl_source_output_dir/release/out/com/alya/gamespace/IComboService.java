/*
 * This file is auto-generated.  DO NOT MODIFY.
 * Using: C:\Users\E15\AppData\Local\Android\Sdk\build-tools\35.0.0\aidl.exe -pC:\Users\E15\AppData\Local\Android\Sdk\platforms\android-36\framework.aidl -oC:\appkhim\GameSpace-source\GameSpace\app\build\generated\aidl_source_output_dir\release\out -IC:\appkhim\GameSpace-source\GameSpace\app\src\main\aidl -IC:\appkhim\GameSpace-source\GameSpace\app\src\release\aidl -dC:\Users\E15\AppData\Local\Temp\aidl16018845552746685682.d C:\appkhim\GameSpace-source\GameSpace\app\src\main\aidl\com\alya\gamespace\IComboService.aidl
 */
package com.alya.gamespace;
public interface IComboService extends android.os.IInterface
{
  /** Default implementation for IComboService. */
  public static class Default implements com.alya.gamespace.IComboService
  {
    @Override public void destroy() throws android.os.RemoteException
    {
    }
    @Override public java.lang.String info() throws android.os.RemoteException
    {
      return null;
    }
    @Override public boolean tap(int[] xs, int[] ys, int downMs) throws android.os.RemoteException
    {
      return false;
    }
    @Override
    public android.os.IBinder asBinder() {
      return null;
    }
  }
  /** Local-side IPC implementation stub class. */
  public static abstract class Stub extends android.os.Binder implements com.alya.gamespace.IComboService
  {
    /** Construct the stub at attach it to the interface. */
    @SuppressWarnings("this-escape")
    public Stub()
    {
      this.attachInterface(this, DESCRIPTOR);
    }
    /**
     * Cast an IBinder object into an com.alya.gamespace.IComboService interface,
     * generating a proxy if needed.
     */
    public static com.alya.gamespace.IComboService asInterface(android.os.IBinder obj)
    {
      if ((obj==null)) {
        return null;
      }
      android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
      if (((iin!=null)&&(iin instanceof com.alya.gamespace.IComboService))) {
        return ((com.alya.gamespace.IComboService)iin);
      }
      return new com.alya.gamespace.IComboService.Stub.Proxy(obj);
    }
    @Override public android.os.IBinder asBinder()
    {
      return this;
    }
    @Override public boolean onTransact(int code, android.os.Parcel data, android.os.Parcel reply, int flags) throws android.os.RemoteException
    {
      java.lang.String descriptor = DESCRIPTOR;
      if (code >= android.os.IBinder.FIRST_CALL_TRANSACTION && code <= android.os.IBinder.LAST_CALL_TRANSACTION) {
        data.enforceInterface(descriptor);
      }
      if (code == INTERFACE_TRANSACTION) {
        reply.writeString(descriptor);
        return true;
      }
      switch (code)
      {
        case TRANSACTION_destroy:
        {
          this.destroy();
          reply.writeNoException();
          break;
        }
        case TRANSACTION_info:
        {
          java.lang.String _result = this.info();
          reply.writeNoException();
          reply.writeString(_result);
          break;
        }
        case TRANSACTION_tap:
        {
          int[] _arg0;
          _arg0 = data.createIntArray();
          int[] _arg1;
          _arg1 = data.createIntArray();
          int _arg2;
          _arg2 = data.readInt();
          boolean _result = this.tap(_arg0, _arg1, _arg2);
          reply.writeNoException();
          reply.writeInt(((_result)?(1):(0)));
          break;
        }
        default:
        {
          return super.onTransact(code, data, reply, flags);
        }
      }
      return true;
    }
    private static class Proxy implements com.alya.gamespace.IComboService
    {
      private android.os.IBinder mRemote;
      Proxy(android.os.IBinder remote)
      {
        mRemote = remote;
      }
      @Override public android.os.IBinder asBinder()
      {
        return mRemote;
      }
      public java.lang.String getInterfaceDescriptor()
      {
        return DESCRIPTOR;
      }
      @Override public void destroy() throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          boolean _status = mRemote.transact(Stub.TRANSACTION_destroy, _data, _reply, 0);
          _reply.readException();
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
      }
      @Override public java.lang.String info() throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        java.lang.String _result;
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          boolean _status = mRemote.transact(Stub.TRANSACTION_info, _data, _reply, 0);
          _reply.readException();
          _result = _reply.readString();
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
        return _result;
      }
      @Override public boolean tap(int[] xs, int[] ys, int downMs) throws android.os.RemoteException
      {
        android.os.Parcel _data = android.os.Parcel.obtain();
        android.os.Parcel _reply = android.os.Parcel.obtain();
        boolean _result;
        try {
          _data.writeInterfaceToken(DESCRIPTOR);
          _data.writeIntArray(xs);
          _data.writeIntArray(ys);
          _data.writeInt(downMs);
          boolean _status = mRemote.transact(Stub.TRANSACTION_tap, _data, _reply, 0);
          _reply.readException();
          _result = (0!=_reply.readInt());
        }
        finally {
          _reply.recycle();
          _data.recycle();
        }
        return _result;
      }
    }
    static final int TRANSACTION_destroy = (android.os.IBinder.FIRST_CALL_TRANSACTION + 16777114);
    static final int TRANSACTION_info = (android.os.IBinder.FIRST_CALL_TRANSACTION + 1);
    static final int TRANSACTION_tap = (android.os.IBinder.FIRST_CALL_TRANSACTION + 2);
  }
  /** @hide */
  public static final java.lang.String DESCRIPTOR = "com.alya.gamespace.IComboService";
  public void destroy() throws android.os.RemoteException;
  public java.lang.String info() throws android.os.RemoteException;
  public boolean tap(int[] xs, int[] ys, int downMs) throws android.os.RemoteException;
}
