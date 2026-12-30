//
// JNI bridge for the on-screen virtual gamepad (TouchControlsView.java).
// Just stores whatever the UI thread last reported; CaptureTouchPad() in
// skel/sdl2/sdl2.cpp reads it once per frame on the game thread.
//

#if defined ANDROID

#include "common.h"
#include <jni.h>
#include "AndroidMain.h"
#include "TouchControls.h"
#include "Frontend.h"
#include "PlayerPed.h"
#include "PlayerInfo.h"
#include "CutsceneMgr.h"
#include "General.h"
#include "Pad.h"
#include "ModelIndices.h"

TouchPadState g_TouchState = {};

// Keep in sync with TouchControlsView.BTN_* constants.
enum {
	BTN_CIRCLE = 0,
	BTN_CROSS,
	BTN_SQUARE,
	BTN_TRIANGLE,
	BTN_L1,
	BTN_R1,
	BTN_L2,
	BTN_R2,
	BTN_SELECT,
	BTN_START,
	BTN_L3,
	BTN_R3,
	BTN_DPAD_UP,
	BTN_DPAD_DOWN,
	BTN_DPAD_LEFT,
	BTN_DPAD_RIGHT,
};

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetStick(JNIEnv *env, jobject obj, jint stick, jfloat x, jfloat y)
{
	if (stick == 0) {
		g_TouchState.leftX = x;
		g_TouchState.leftY = y;
	} else {
		g_TouchState.rightX = x;
		g_TouchState.rightY = y;
	}
}

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetMenuMouse(JNIEnv *env, jobject obj, jfloat x, jfloat y, jboolean down)
{
	g_TouchState.menuMouseX = x;
	g_TouchState.menuMouseY = y;
	g_TouchState.menuMouseDown = down;
}

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetButton(JNIEnv *env, jobject obj, jint button, jboolean pressed)
{
	switch (button) {
		case BTN_CIRCLE:      g_TouchState.circle = pressed; break;
		case BTN_CROSS:       g_TouchState.cross = pressed; break;
		case BTN_SQUARE:      g_TouchState.square = pressed; break;
		case BTN_TRIANGLE:    g_TouchState.triangle = pressed; break;
		case BTN_L1:          g_TouchState.leftShoulder1 = pressed; break;
		case BTN_R1:          g_TouchState.rightShoulder1 = pressed; break;
		case BTN_L2:          g_TouchState.leftShoulder2 = pressed; break;
		case BTN_R2:          g_TouchState.rightShoulder2 = pressed; break;
		case BTN_SELECT:      g_TouchState.select = pressed; break;
		case BTN_START:       g_TouchState.start = pressed; break;
		case BTN_L3:          g_TouchState.leftStickClick = pressed; break;
		case BTN_R3:          g_TouchState.rightStickClick = pressed; break;
		case BTN_DPAD_UP:     g_TouchState.dpadUp = pressed; break;
		case BTN_DPAD_DOWN:   g_TouchState.dpadDown = pressed; break;
		case BTN_DPAD_LEFT:   g_TouchState.dpadLeft = pressed; break;
		case BTN_DPAD_RIGHT:  g_TouchState.dpadRight = pressed; break;
		default: break;
	}
}

// The SALTAR button calls this directly instead of simulating a Cross press.
// CCutsceneMgr::Update()'s own skip check additionally requires
// TheCamera.Cams[...].Mode == CCam::MODE_FLYBY and ms_cutsceneLoadStatus ==
// CUTSCENE_LOADING_0 to even look at input that frame, on top of routing
// through CPad's OldState/NewState edge detection -- too many ways for a
// synthetic press to land on the wrong frame and be missed. Call the actual
// skip function ourselves; the only thing worth preserving from that check
// is not skipping the finale, which is deliberately not skippable.
extern "C" JNIEXPORT void JNICALL
Java_com_revc_game_TouchControlsView_nativeSkipCutscene(JNIEnv *env, jobject obj)
{
	if (!CCutsceneMgr::IsRunning())
		return;
	if (!CGeneral::faststricmp(CCutsceneMgr::GetCutsceneName(), "finale"))
		return; // faststricmp returns false when the strings match

	CCutsceneMgr::FinishCutscene();
}

// 0 = frontend/menu, 1 = on foot, 2 = in a vehicle, 3 = cutscene playing.
// Polled from Java on a timer to decide which touch layout to show.
extern "C" JNIEXPORT jint JNICALL
Java_com_revc_game_TouchControlsView_nativeGetGameContext(JNIEnv *env, jobject obj)
{
	if (FrontEndMenuManager.GetIsMenuActive())
		return 0;

	// Cutscenes take control away from the player entirely; showing movement/
	// action buttons during one is just confusing. CCutsceneMgr::Update()
	// already skips on CPad::GetPad(0)->GetCrossJustDown() (or Start during
	// the intro) -- we just need a big, obvious button wired to the same
	// Cross press.
	if (CCutsceneMgr::IsRunning())
		return 3;

	CPlayerPed *player = FindPlayerPed();
	if (player != nullptr && player->InVehicle())
		return 2;

	return 1;
}


// ---- Cheats menu -------------------------------------------------------
extern void SpecialCarCheats();
extern void WeaponCheat1();
extern void WeaponCheat2();
extern void WeaponCheat3();
extern void HealthCheat();
extern void ArmourCheat();
extern void MoneyCheat();
extern void WantedLevelUpCheat();
extern void WantedLevelDownCheat();
extern void SunnyWeatherCheat();
extern void ExtraSunnyWeatherCheat();
extern void CloudyWeatherCheat();
extern void RainyWeatherCheat();
extern void FoggyWeatherCheat();
extern void FastWeatherCheat();
extern void FastTimeCheat();
extern void SlowTimeCheat();
extern void BlowUpCarsCheat();
extern void ChangePlayerCheat();
extern void MayhemCheat();
extern void EverybodyAttacksPlayerCheat();
extern void WeaponsForAllCheat();
extern void ChittyChittyBangBangCheat();
extern void StrongGripCheat();
extern void TrafficLightsCheat();
extern void MadCarsCheat();
extern void BlackCarsCheat();
extern void PinkCarsCheat();
extern void OnlyRenderWheelsCheat();
extern void FannyMagnetCheat();
extern void VehicleCheat(int model);
struct RevcCheat { const char *cat, *name, *desc; void (*fn)(); int model; };
static int revcPendingCheat = -1;
static int revcFrames = 0;
extern "C" int revc_frame_count(void) { return revcFrames; }
static const RevcCheat *revcCheats(int *count) {
    static const RevcCheat list[] = {   // built on first use: model ids are set at run time
    { "Player", "Weapons set 1", "Basic weapons: bat, pistol, shotgun and more", WeaponCheat1, -1 },
    { "Player", "Weapons set 2", "Stronger weapons set", WeaponCheat2, -1 },
    { "Player", "Weapons set 3", "Heaviest weapons, including the rocket launcher class", WeaponCheat3, -1 },
    { "Player", "Full health", "Refills health and repairs your car", HealthCheat, -1 },
    { "Player", "Full armour", "Gives body armour", ArmourCheat, -1 },
    { "Player", "Money", "Adds cash", MoneyCheat, -1 },
    { "Player", "Random look", "Changes your character to a random person", ChangePlayerCheat, -1 },
    { "Police", "Raise wanted level", "Adds two wanted stars", WantedLevelUpCheat, -1 },
    { "Police", "Clear wanted level", "Police stop chasing you", WantedLevelDownCheat, -1 },
    { "Spawn vehicle", "Rhino tank", "Army tank appears on the nearest road", nullptr, MI_RHINO },
    { "Spawn vehicle", "Infernus", "Fast sports car", nullptr, MI_INFERNUS },
    { "Spawn vehicle", "Cheetah", "Fast sports car", nullptr, MI_CHEETAH },
    { "Spawn vehicle", "Banshee", "Open-top sports car", nullptr, MI_BANSHEE },
    { "Spawn vehicle", "Bloodring racer A", "Banger race car", nullptr, MI_BLOODRA },
    { "Spawn vehicle", "Bloodring racer B", "Banger race car, second style", nullptr, MI_BLOODRB },
    { "Spawn vehicle", "Hotring racer A", "Very fast race car", nullptr, MI_HOTRINA },
    { "Spawn vehicle", "Hotring racer B", "Very fast race car, second style", nullptr, MI_HOTRINB },
    { "Spawn vehicle", "Sabre Turbo", "Muscle car", nullptr, MI_SABRETUR },
    { "Spawn vehicle", "Caddy", "Golf cart", nullptr, MI_CADDY },
    { "Spawn vehicle", "Trashmaster", "Garbage truck", nullptr, MI_TRASH },
    { "Spawn vehicle", "Hearse", "The Romero funeral car", nullptr, MI_ROMERO },
    { "Spawn vehicle", "Love Fist limo", "Band limousine", nullptr, MI_LOVEFIST },
    { "Spawn vehicle", "Police car", "Also lets you start vigilante missions", nullptr, MI_POLICE },
    { "Spawn vehicle", "Taxi", "Also lets you start taxi missions", nullptr, MI_TAXI },
    { "Spawn vehicle", "Ambulance", "Also lets you start paramedic missions", nullptr, MI_AMBULAN },
    { "Spawn vehicle", "Fire truck", "Also lets you start firefighter missions", nullptr, MI_FIRETRUCK },
    { "Vehicles", "Better handling", "Cars grip the road much better", StrongGripCheat, -1 },
    { "Vehicles", "Flying cars", "Cars can glide when driven fast", ChittyChittyBangBangCheat, -1 },
    { "Vehicles", "Upgraded cars", "Some cars get bigger wheels and more power", SpecialCarCheats, -1 },
    { "Vehicles", "Blow up cars", "Every nearby vehicle explodes", BlowUpCarsCheat, -1 },
    { "Vehicles", "Green lights", "All traffic lights stay green", TrafficLightsCheat, -1 },
    { "Vehicles", "Angry traffic", "Drivers become aggressive", MadCarsCheat, -1 },
    { "Vehicles", "Black cars", "All traffic turns black", BlackCarsCheat, -1 },
    { "Vehicles", "Pink cars", "All traffic turns pink", PinkCarsCheat, -1 },
    { "Vehicles", "Invisible cars", "Only the wheels are drawn", OnlyRenderWheelsCheat, -1 },
    { "Weather and time", "Sunny", "Clear sky", SunnyWeatherCheat, -1 },
    { "Weather and time", "Very sunny", "Bright hot day", ExtraSunnyWeatherCheat, -1 },
    { "Weather and time", "Cloudy", "Grey sky", CloudyWeatherCheat, -1 },
    { "Weather and time", "Rain", "Starts raining", RainyWeatherCheat, -1 },
    { "Weather and time", "Fog", "Thick fog", FoggyWeatherCheat, -1 },
    { "Weather and time", "Fast clock", "Weather and time pass quickly", FastWeatherCheat, -1 },
    { "Weather and time", "Speed up game", "Everything moves faster", FastTimeCheat, -1 },
    { "Weather and time", "Slow motion", "Everything moves slower", SlowTimeCheat, -1 },
    { "City chaos", "Riot", "People fight each other", MayhemCheat, -1 },
    { "City chaos", "Everyone attacks you", "All people turn on you", EverybodyAttacksPlayerCheat, -1 },
    { "City chaos", "Armed people", "Pedestrians carry weapons", WeaponsForAllCheat, -1 },
    { "City chaos", "Charm", "Some people follow you around", FannyMagnetCheat, -1 },
    };
    *count = (int)(sizeof(list) / sizeof(list[0]));
    return list;
}
static bool revcPlaying(void) { return !FrontEndMenuManager.GetIsMenuActive() && !CCutsceneMgr::IsRunning() && FindPlayerPed() != nullptr; }
// Runs on the game thread, only while actually playing.
void revcRunPendingCheat(void) {
    if (revcPendingCheat < 0 || !revcPlaying()) return;
    int n; const RevcCheat *c = revcCheats(&n);
    int i = revcPendingCheat;
    revcPendingCheat = -1;
    if (i >= n) return;
    if (c[i].fn) c[i].fn(); else VehicleCheat(c[i].model);
}
extern "C" JNIEXPORT jint JNICALL Java_com_revc_game_CheatMenu_nativeCount(JNIEnv *, jclass) { int n; revcCheats(&n); return n; }
extern "C" JNIEXPORT jstring JNICALL Java_com_revc_game_CheatMenu_nativeText(JNIEnv *env, jclass, jint i, jint part) {
    int n; const RevcCheat *c = revcCheats(&n);
    if (i < 0 || i >= n) return env->NewStringUTF("");
    return env->NewStringUTF(part == 0 ? c[i].cat : part == 1 ? c[i].name : c[i].desc);
}
extern "C" JNIEXPORT void JNICALL Java_com_revc_game_CheatMenu_nativeRequest(JNIEnv *, jclass, jint i) { revcPendingCheat = i; }
#endif
