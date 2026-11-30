// Reverse-engineered from the ECARX E02 head unit's com.malaysia.ConnectService; method order must
// match the service's ICPAAServiceStateCallback transaction codes (1..10). DiPlay does not register
// one, but ICPAAService declares registerStateCallback/unregisterStateCallback before
// unregisterCallback, so the type is needed to keep the transaction codes aligned.
package com.malaysia.ConnectServiceApi.CPAAService;

interface ICPAAServiceStateCallback {
    void onStateChange(int type, int state);
    void onCPAAVRStateChange(int state);
    void onCPAAConnectStateChange(int state);
    void onPageStateChange(int state);
    void onPhoneCallStateChange(int state);
    void onAudioStateChange(int state);
    void onMicStateChange(int state);
    void onNavStateChange(int state);
    void onConnectTypeChange(int type);
    void onCPAACallInfoForJson(String json);
}
