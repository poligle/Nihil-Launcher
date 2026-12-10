# Shizuku's server sends its binder as a Parcelable of this name: the name and its CREATOR stay.
-keep class moe.shizuku.api.BinderContainer {
    public static final android.os.Parcelable$Creator CREATOR;
}
