// Reverse-engineered from the ECARX E02 head unit's com.malaysia.ConnectService; method order must
// match the service's ICPAAServiceCallback transaction codes (1..20). The head unit's
// com.malaysia.btphone asks this callback for the CarPlay state and forwards call keys to it.
package com.malaysia.ConnectServiceApi.CPAAService;

import com.malaysia.ConnectServiceApi.CPAAService.CPAACallInfo;

interface ICPAAServiceCallback {
    boolean onCommand(int command);
    int onGetCPAAState(int type);
    int onGetCPAAVRState();
    int onGetCPAAConnectState();
    int onGetPageState();
    int onGetPhoneCallState();
    int onGetAudioState();
    int onGetMicState();
    int onOpenPhoneCall();
    int onOpenMusic();
    int onToHome();
    int onOpenNav();
    int onGetNavState();
    boolean onIHUStateForJson(String json);
    int onOpenCPAA(int flag);
    int onGetCPAAConnectType();
    int onControlCall(int action);
    CPAACallInfo onGetCallInfo();
    String onGetCallInfoForJson();
    int onDisConnectCPAA();
}
