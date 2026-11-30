package com.malaysia.ConnectServiceApi.CPAAService;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * The ECARX E02 head unit's CPAAServiceCallback.onGetCallInfo return type.
 *
 * DiPlay answers that query with null. The class exists so the copied AIDL compiles and so the
 * generated stub can write a typed null; the vendor's proxy never receives a non-null value from
 * this client. The fields are intentionally not decoded because nothing reads them.
 */
public class CPAACallInfo implements Parcelable {
    public CPAACallInfo() {
    }

    protected CPAACallInfo(Parcel in) {
    }

    public static final Creator<CPAACallInfo> CREATOR = new Creator<CPAACallInfo>() {
        @Override
        public CPAACallInfo createFromParcel(Parcel in) {
            return new CPAACallInfo(in);
        }

        @Override
        public CPAACallInfo[] newArray(int size) {
            return new CPAACallInfo[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
    }
}
