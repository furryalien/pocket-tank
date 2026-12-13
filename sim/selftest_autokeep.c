/* selftest_autokeep.c - --selftest-autokeep: THE AUTO-KEEPER (common/autokeep.h), the touch apps' chores.
 *   A  GRASS: a grown garden is cut back - every frond past 2/3 of its ceiling ends between the nursery height and
 *      half its ceiling, the fronds at their own heights (ragged, not a hedge), the bed still a nursery; a short
 *      frond is never touched; no trims / trim_px counted (no sand dollars)
 *   B  GLASS: a dirty glass is wiped clean, a glass under ALGAE_DIRTY is left alone; no colonies / cells counted
 *   C  FOOD: a hungry fish with empty water gets a meal of the tank's own pellets; not with food in the water, not
 *      at night, not with AUTO FEED off, not again within the gap
 *   D  LIGHTS: out when the clock passes 21:30, on when it passes 07:00 (across midnight too), only at those
 *      moments - a light switched by hand in between stays
 *   E  BUSY: nothing while setup, a page or a tool has the glass, and a switch time passed under a page lands after
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "tank.h"
#include "autokeep.h"

static int g_fail;
#define CHECK(c, ...) do { if (!(c)) { printf("FAIL: " __VA_ARGS__); printf("\n"); g_fail = 1; } } while (0)

static tank_t T;

static void fresh(unsigned seed)
{
    memset(&T, 0, sizeof T);
    tank_init(&T, seed);
    tank_new_population(&T);                            /* (progression_boot makes the pair; no save here) */
    memset(T.food, 0, sizeof T.food);                    /* (tank_init drops a first pinch) */
    autokeep_reset();
}
static void film_until(float cover)                     /* algae until the glass wears more than `cover` */
{
    for (int k = 0; k < 4000 && tank_algae_cover(&T) <= cover; k++) tank_grow_algae(&T, 1);
}
static int food_alive(void) { int n = 0; for (int i = 0; i < MAX_FOOD; i++) n += T.food[i].alive; return n; }
static void starve(float h) { for (int i = 0; i < N_FISH_SLOTS; i++) if (tank_swims(&T, i)) T.fish[i].hunger = h; }

int selftest_autokeep(void)
{
    /* A: grass */
    fresh(4242);
    const int beds = tank_veg_beds(&T);
    for (int b = 0; b < beds; b++) {
        int n; float x0, x1, top; tank_veg_bed(&T, b, &x0, &x1, &top, &n);
        for (int i = 0; i < n; i++) T.veg_h[b][i] = tank_veg_cap(b, i);      /* every frond at its ceiling */
    }
    {   int n0; float x0, x1, top; tank_veg_bed(&T, 0, &x0, &x1, &top, &n0);
        T.veg_h[0][0] = 0.5f * AK_TRIM_AT * tank_veg_cap(0, 0); }           /* ... but one short frond */
    tank_veg_sync(&T);
    const float short0 = T.veg_h[0][0];
    const int trims0 = T.trims; const float px0 = T.trim_px;
    int cut = autokeep_trim(&T), checked = 0, distinct = 0;
    float prev = -1;
    for (int b = 0; b < beds; b++) {
        int n; float x0, x1, top; tank_veg_bed(&T, b, &x0, &x1, &top, &n);
        for (int i = 0; i < n; i++) {
            if (b == 0 && i == 0) continue;
            const float cap = tank_veg_cap(b, i), h = T.veg_h[b][i];
            float lo = AK_CUT_LO * cap; if (lo < VEG_NURSERY + 0.01f) lo = VEG_NURSERY + 0.01f;
            CHECK(h <= AK_TRIM_AT * cap, "bed %d frond %d still %.3f past 2/3 of its ceiling %.3f", b, i, h, cap);
            CHECK(h >= lo - 1e-4f && h <= (AK_CUT_HI * cap > lo ? AK_CUT_HI * cap : lo) + 1e-4f,
                  "bed %d frond %d cut to %.3f, outside %.3f..%.3f", b, i, h, lo, AK_CUT_HI * cap);
            if (prev >= 0 && h != prev) distinct++;
            prev = h; checked++;
        }
    }
    CHECK(T.veg_h[0][0] == short0, "a short frond was cut (%.3f -> %.3f)", short0, T.veg_h[0][0]);
    CHECK(cut == checked, "cut %d fronds of %d grown", cut, checked);
    CHECK(distinct > checked / 2, "the bed was cut as a hedge (%d heights differ of %d)", distinct, checked);
    CHECK(tank_nursery_bed(&T) >= 0, "no nursery bed left after the trim");
    CHECK(T.trims == trims0 && T.trim_px == px0, "the auto-keeper's cut counted as the keeper's (trims %d, px %.1f)", T.trims, T.trim_px);
    CHECK(autokeep_trim(&T) == 0, "a trimmed garden was cut again");
    printf("selftest-autokeep: A grass - %d fronds cut back, %d heights, nursery bed %d\n", cut, distinct + 1, tank_nursery_bed(&T));

    /* B: glass */
    fresh(4243);
    film_until(ALGAE_DIRTY + 0.05f);
    const float cover = tank_algae_cover(&T);
    const int cleaned0 = T.cells_cleaned, col0 = T.algae_colonies;
    int wiped = autokeep_wipe(&T);
    if (cover > ALGAE_DIRTY) {
        CHECK(wiped > 0 && tank_algae_cover(&T) == 0, "a dirty glass (%.2f) was not wiped (%d, %.2f left)", cover, wiped, tank_algae_cover(&T));
    } else CHECK(0, "the glass would not film past %.2f (%.2f): the test needs a dirty glass", ALGAE_DIRTY, cover);
    CHECK(T.cells_cleaned == cleaned0 && T.algae_colonies == col0, "the auto-keeper's wipe counted as the keeper's");
    fresh(4244);
    film_until(0);
    const float light = tank_algae_cover(&T);
    CHECK(light > 0 && light <= ALGAE_DIRTY && autokeep_wipe(&T) == 0, "a lightly filmed glass (%.2f) was wiped", light);
    printf("selftest-autokeep: B glass - %.0f%% film wiped (%d cells); %.0f%% left alone\n", cover * 100, wiped, light * 100);

    /* C: food */
    fresh(4245);
    T.night = false; T.autofeed_off = false;
    starve(AK_FEED_HUNGER - 0.5f);
    CHECK(autokeep_feed(&T) == 0, "fed a tank that is not hungry yet");
    starve(AK_FEED_HUNGER + 1);
    int fed = autokeep_feed(&T);
    CHECK(fed == AK_MEAL, "a hungry tank got %d pellets, not a meal of %d", fed, AK_MEAL);
    for (int i = 0; i < MAX_FOOD; i++) if (T.food[i].alive) CHECK(!T.food[i].from_player, "the meal was the keeper's pellets");
    CHECK(autokeep_feed(&T) == 0, "fed again with food in the water");
    memset(T.food, 0, sizeof T.food);
    T.night = true;  CHECK(autokeep_feed(&T) == 0, "fed at night");
    T.night = false; T.autofeed_off = true; CHECK(autokeep_feed(&T) == 0, "fed with AUTO FEED off");
    T.autofeed_off = false;
    autokeep_reset();                                   /* the gap, through the tick */
    autokeep_did_t d = autokeep_tick(&T, AK_LOOK_S, -1, false);
    CHECK(d.fed == AK_MEAL, "the tick did not feed a hungry tank (%d)", d.fed);
    memset(T.food, 0, sizeof T.food);
    d = autokeep_tick(&T, AK_LOOK_S, -1, false);
    CHECK(d.fed == 0, "fed again %.0f s after a meal (gap %.0f s)", AK_LOOK_S, AK_FEED_GAP_S);
    d = autokeep_tick(&T, AK_FEED_GAP_S, -1, false);
    CHECK(d.fed == AK_MEAL, "no meal after the gap (%d)", d.fed);
    printf("selftest-autokeep: C food - a meal of %d at hunger %.1f; none full, at night, AUTO FEED off or within %.0f s\n", AK_MEAL, AK_FEED_HUNGER, AK_FEED_GAP_S);

    /* D: lights */
    fresh(4246);
    starve(0);
    autokeep_tick(&T, AK_LOOK_S, 21 * 60 + 28, false);  /* the first look only takes the time */
    CHECK(!tank_light_off_kept(&T), "the light went out at the first look (21:28)");
    d = autokeep_tick(&T, AK_LOOK_S, 21 * 60 + 31, false);
    CHECK(d.lights == -1 && tank_light_off_kept(&T), "the light did not go out at 21:30 (%d, off %d)", d.lights, tank_light_off_kept(&T));
    tank_toggle_light(&T);                               /* the keeper wants to look at them at 22:00 */
    d = autokeep_tick(&T, AK_LOOK_S, 22 * 60, false);
    CHECK(d.lights == 0 && !tank_light_off_kept(&T), "the keeper's light was put out again between the switch times");
    tank_toggle_light(&T);                               /* ... and off again */
    d = autokeep_tick(&T, AK_LOOK_S, 23 * 60 + 59, false);
    d = autokeep_tick(&T, AK_LOOK_S, 0 * 60 + 1, false); /* midnight */
    CHECK(d.lights == 0 && tank_light_off_kept(&T), "midnight switched the light");
    d = autokeep_tick(&T, AK_LOOK_S, 7 * 60 + 2, false);
    CHECK(d.lights == 1 && !tank_light_off_kept(&T), "the light did not come on at 07:00 (%d)", d.lights);
    d = autokeep_tick(&T, AK_LOOK_S, 22 * 60, false);   /* away from 07:02 to 22:00: only 21:30 passed */
    CHECK(d.lights == -1 && tank_light_off_kept(&T), "21:30 passed while away did not put the light out");
    d = autokeep_tick(&T, AK_LOOK_S, 8 * 60, false);    /* away from 22:00 to 08:00: 07:00 passed */
    CHECK(d.lights == 1 && !tank_light_off_kept(&T), "07:00 passed while away did not light the tank");
    d = autokeep_tick(&T, AK_LOOK_S, 7 * 60 + 30, false); /* away from 08:00 to 07:30 next day: 21:30 then 07:00 - on stands */
    CHECK(d.lights == 0 && !tank_light_off_kept(&T), "a day away left the light %s", tank_light_off_kept(&T) ? "off" : "on");
    printf("selftest-autokeep: D lights - out at 21:30, on at 07:00, the keeper's switch kept between, a day away handled\n");

    /* E: busy */
    fresh(4247);
    starve(AK_FEED_HUNGER + 1);
    autokeep_tick(&T, AK_LOOK_S, 21 * 60 + 20, false);  /* (the time taken; a first meal) */
    memset(T.food, 0, sizeof T.food);
    film_until(ALGAE_DIRTY + 0.05f);
    const float dirty = tank_algae_cover(&T);
    d = autokeep_tick(&T, AK_FEED_GAP_S, 21 * 60 + 40, true);
    CHECK(d.trimmed == 0 && d.wiped == 0 && d.fed == 0 && d.lights == 0 && !tank_light_off_kept(&T) && food_alive() == 0,
          "the auto-keeper worked while busy");
    d = autokeep_tick(&T, AK_LOOK_S, 21 * 60 + 41, false);
    CHECK(d.lights == -1, "the 21:30 passed under a page did not land after it");
    CHECK(d.wiped > 0 && d.fed == AK_MEAL, "the chores waited under a page did not run after it (wiped %d, fed %d)", d.wiped, d.fed);
    printf("selftest-autokeep: E busy - nothing under a page (glass %.0f%%), all of it after\n", dirty * 100);

    printf(g_fail ? "selftest-autokeep: FAIL\n" : "selftest-autokeep: PASS\n");
    return g_fail;
}
