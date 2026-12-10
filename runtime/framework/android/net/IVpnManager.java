package android.net;

/** (hidden) The VPN service as VpnService and VpnManager call it (a2w.VpnManagerService in the page). */
public interface IVpnManager extends android.os.IInterface {
    boolean prepareVpn(String oldPackage, String newPackage, int userId) throws android.os.RemoteException;
    void setVpnPackageAuthorization(String packageName, int userId, int vpnType) throws android.os.RemoteException;
    android.os.ParcelFileDescriptor establishVpn(com.android.internal.net.VpnConfig config) throws android.os.RemoteException;
    boolean addVpnAddress(String address, int prefixLength) throws android.os.RemoteException;
    boolean removeVpnAddress(String address, int prefixLength) throws android.os.RemoteException;
    boolean setUnderlyingNetworksForVpn(Network[] networks) throws android.os.RemoteException;
    boolean provisionVpnProfile(PlatformVpnProfile profile, String packageName) throws android.os.RemoteException;
    void deleteVpnProfile(String packageName) throws android.os.RemoteException;
    String startVpnProfile(String packageName) throws android.os.RemoteException;
    void stopVpnProfile(String packageName) throws android.os.RemoteException;
    VpnProfileState getProvisionedVpnProfileState(String packageName) throws android.os.RemoteException;
    boolean isCallerCurrentAlwaysOnVpnApp() throws android.os.RemoteException;
    boolean isCallerCurrentAlwaysOnVpnLockdownApp() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVpnManager {
        static final String DESCRIPTOR = "android.net.IVpnManager";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVpnManager asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IVpnManager ? (IVpnManager) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}
