package moe.shizuku.api

import android.os.IBinder
import android.os.Parcel
import android.os.Parcelable

/** The name is Shizuku's: its server sends its binder in a Bundle, as a Parcelable of this class. */
class BinderContainer(@JvmField val binder: IBinder?) : Parcelable {
    override fun describeContents() = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = dest.writeStrongBinder(binder)

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<BinderContainer> {
            override fun createFromParcel(source: Parcel) = BinderContainer(source.readStrongBinder())
            override fun newArray(size: Int) = arrayOfNulls<BinderContainer>(size)
        }
    }
}
