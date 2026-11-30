// Reverse-engineered from the ECARX E02 head unit's com.malaysia.ConnectService; method order is
// the vendor transaction order (1..35) and must not change. The service is exported and its
// ServiceProxy binds with extra ServiceName=CPAAService.
package com.malaysia.ConnectServiceApi.CPAAService;

import com.malaysia.ConnectServiceApi.CPAAService.CPAACallInfo;
import com.malaysia.ConnectServiceApi.CPAAService.ICPAAServiceCallback;
import com.malaysia.ConnectServiceApi.CPAAService.ICPAAServiceStateCallback;

interface ICPAAService {
    boolean registerCallback(ICPAAServiceCallback callback);
    boolean registerStateCallback(ICPAAServiceStateCallback callback);
    boolean unregisterCallback(ICPAAServiceCallback callback);
    boolean unregisterStateCallback(ICPAAServiceStateCallback callback);
    int getAPAAState(int type);
    int getCPAAVRState();
    int getCPAAConnectState();
    int getPageState();
    int getPhoneCallState();
    int getAudioState();
    int getMicState();
    int openPhoneCall();
    int openMusic();
    int toHome();
    boolean notifyStateChange(int type, int state);
    boolean notifySiriStateChange(int state);
    boolean notifyCPAAConnectStateChange(int state);
    boolean notifyPageStateChange(int state);
    boolean notifyPhoneCallStateChange(int state);
    boolean notifyAudioStateChange(int state);
    boolean notifyMicStateChange(int state);
    int getNavState();
    boolean notifyNavStateChange(int state);
    int openNav();
    boolean notifyIHUStateForJson(String json);
    int openCPAA(int flag);
    int getStateSyncData();
    void setStateSyncData(int state);
    int getCPAAConnectType();
    boolean notifyCPAAConnectTypeChange(int type);
    int controlCall(int action);
    CPAACallInfo getCallInfo();
    String getCallInfoForJson();
    boolean notifyCPAACallInfoForJson(String json);
    int disconnectCPAA();
}
