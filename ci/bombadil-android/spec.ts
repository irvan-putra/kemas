// Properties of kemas, checked through Bombadil's Android driver.
//
// Each step the driver reports the app's windows and their view tree, the intents it blocked,
// and the oracles it drains: crashes and ANRs from IActivityController and exit-info, uncaught
// exceptions from its in-process JVMTI agent (the debug APK is debuggable, so it is armed), and
// the app's own logcat errors. The properties below read that state. They are the app's
// promises rather than a tour of its screens: a crash is a bug wherever it happens, the app
// belongs in front, and Delete is the one destructive control here, so it always asks first.
import { always, eventually, now, type JSON } from "@antithesishq/bombadil";
import { actions, extract, string, weighted } from "@antithesishq/bombadil/external";

/** A node as the adb driver reports it. */
type Node = {
  id: string;
  resourceId: string;
  class: string;
  text: string;
  desc: string;
  label: string;
  hint?: string;
  error?: string;
  stateDesc?: string;
  password?: boolean;
  clickable: boolean;
  scrollable: boolean;
  scrollDirs?: string[];
  range?: { min: number; max: number; current: number };
  enabled: boolean;
  checked: boolean;
  selected: boolean;
  focused: boolean;
  editable: boolean;
  bounds: number[];
  children: Node[];
};

type Window = {
  type: string;
  package: string;
  title: string;
  active: boolean;
  focused?: boolean;
  occluded?: boolean;
  nodes: Node[];
};

/** A hand-off to another app that the driver refused during the last action. */
type BlockedIntent = {
  action: string | null;
  data: string | null;
  package: string | null;
  component?: string | null;
};

type State = {
  package: string | null;
  activity: string | null;
  focus: string | null;
  lastAction: JSON;
  blockedIntents: BlockedIntent[];
  crashes?: unknown[];
  anrs?: unknown[];
  exceptions?: unknown[];
  logcatErrors?: string[];
  windows: Window[];
};

const APP = "com.vanipy.kemas";
/** The system's permission dialog: part of the app's own flow when it asks for something. */
const PERMISSION_DIALOGS = [
  "com.android.permissioncontroller",
  "com.google.android.permissioncontroller",
];
const CRASH_OR_ANR = /keeps stopping|has stopped|isn.t responding/;
/** This app, by the name on its launcher icon. */
const APP_NAME = /kemas/i;
/** The field only Home has. Back from Home closes the app, so it is never taken from there. */
const HOME_FIELD = "Area name";
/** A row's own Delete. The dialog's answers are "Delete it" and "Cancel". */
const ROW_DELETE = /^Delete( this check)?$/;
const DIALOG_CONFIRM = "Delete it";
const DIALOG_CANCEL = "Cancel";

type Flat = Omit<Node, "children" | "text" | "desc" | "bounds">;

function flatten(nodes: Node[], into: Flat[] = []): Flat[] {
  for (const { children, text, desc, bounds, ...node } of nodes) {
    into.push(node);
    flatten(children, into);
  }
  return into;
}

const isApp = (p: string | null) => p === APP;
const isPermissionDialog = (p: string | null) =>
  p !== null && PERMISSION_DIALOGS.includes(p);

/** The app's focused or topmost window, never an occluded one, the status bar or the keyboard. */
const activeAppWindows = (s: State): Window[] => {
  const appWindows = s.windows.filter(
    (w) => w.type === "application" && isApp(w.package) && !w.occluded,
  );
  const focused = appWindows.filter((w) => w.focused);
  if (focused.length > 0) return focused;
  const active = appWindows.filter((w) => w.active);
  if (active.length > 0) return active;
  return appWindows.slice(0, 1);
};

/** Nodes of the app's own focused/topmost window. */
const appNodes = (s: State) => flatten(activeAppWindows(s).flatMap((w) => w.nodes));

/** Nodes of the system permission dialog, when it is the one in front. */
const permissionNodes = (s: State) =>
  flatten(
    s.windows
      .filter(
        (w) =>
          w.type === "application" && isPermissionDialog(w.package) && !w.occluded,
      )
      .flatMap((w) => w.nodes),
  );

const pkg = extract((s: State) => s.package);
const nodes = extract(appNodes);
const permission = extract(permissionNodes);
const crashes = extract((s: State) => s.crashes ?? []);
const anrs = extract((s: State) => s.anrs ?? []);
const exceptions = extract((s: State) => s.exceptions ?? []);
const logcatErrors = extract((s: State) => s.logcatErrors ?? []);
const blocked = extract((s: State) => s.blockedIntents ?? []);
/** The label of the node the last action tapped, when that action was a tap. */
const tappedLabel = extract((s: State) => {
  const tap = (s.lastAction as { Tap?: { label?: string } } | null)?.Tap;
  return tap?.label ?? null;
});
/** Window titles and labels that read like a crash or ANR dialog **about this app**. */
const crashOrAnr = extract((s: State) =>
  s.windows.flatMap((w) =>
    [w.title, ...flatten(w.nodes).map((n) => n.label)].filter(
      (l) => CRASH_OR_ANR.test(l) && APP_NAME.test(l),
    ),
  ),
);

/**
 * A "not responding" dialog about some other process. On a headless emulator the launcher does
 * this before the app under test ever starts, and its dialog owns the screen until it is
 * answered; it is an obstacle to clear, not a property of this app.
 */
const foreignDialogWindows = (s: State) =>
  s.windows.filter(
    (w) =>
      w.type === "application" &&
      !isApp(w.package) &&
      !isPermissionDialog(w.package) &&
      !w.occluded &&
      flatten(w.nodes).some(
        (n) => CRASH_OR_ANR.test(n.label ?? "") && !APP_NAME.test(n.label ?? ""),
      ),
  );
const systemDialog = extract((s: State) =>
  flatten(foreignDialogWindows(s).flatMap((w) => w.nodes)),
);

const inApp = () => isApp(pkg.current);
const inPermissionDialog = () => isPermissionDialog(pkg.current);
const onHome = () =>
  inApp() && nodes.current.some((n) => (n.label ?? "").includes(HOME_FIELD));
const systemDialogUp = () => systemDialog.current.length > 0;
const dialogIsUp = () =>
  nodes.current.some((n) => n.label === DIALOG_CONFIRM) &&
  nodes.current.some((n) => n.label === DIALOG_CANCEL);

// Properties

/**
 * The app comes back to the front, and quickly. It is not in front in every state: the driver
 * starts it and the first state is still the launcher, and a run that leaves it for Home is
 * brought back by LaunchApp. What the app promises is that it does not stay away, so this is a
 * bounded wait rather than an always, the shape the driver's own example uses for the same
 * reason.
 */
const notInFront = () => !inApp() && !inPermissionDialog() && !systemDialogUp();

export const appInForeground = always(() =>
  now(notInFront).implies(
    eventually(() => inApp() || inPermissionDialog()).within(5, "seconds"),
  ),
);

/** No "keeps stopping" or "isn't responding" dialog ever shows. */
export const noCrashOrAnrDialog = always(() => crashOrAnr.current.length === 0);

/** No crash reported by IActivityController, exit-info or dropbox. */
export const noCrashes = always(() => crashes.current.length === 0);

/** No ANR reported by IActivityController, exit-info or dropbox. */
export const noAnrs = always(() => anrs.current.length === 0);

/** No uncaught exception seen by the in-process JVMTI agent. */
export const noExceptions = always(() => exceptions.current.length === 0);

/** Nothing the app itself logged at error level. */
export const noAppLogcatErrors = always(() => logcatErrors.current.length === 0);

/**
 * Delete always asks first: an area or a check goes only from the dialog's "Delete it", never
 * from the row's own Delete. A tap on a row's Delete therefore has to leave that dialog up.
 */
export const deleteAsksBeforeItDeletes = always(() => {
  if (!inApp()) return true;
  const label = tappedLabel.current;
  if (label === null || !ROW_DELETE.test(label)) return true;
  // The state that carries a tap is the one the tap produced, so the dialog it opened is up in
  // this same state. Asking for it in the next state instead demanded the dialog still be up
  // after the answer was tapped, which is not what the app promises, and it fired on every
  // delete the first campaign took.
  return dialogIsUp();
});

/** Nothing hands off to another app: this app has no business opening one. */
export const noIntentsLeaveTheApp = always(() => blocked.current.length === 0);

// Actions

const short = (label: string | undefined) => (label ?? "").slice(0, 40);

/** Taps one of the app's visible, enabled, clickable nodes. */
const tap = actions(() =>
  inApp()
    ? nodes.current
        .filter((n) => n.clickable && n.enabled)
        .map((n) => ({ Tap: { node: n.id, label: short(n.label) } }))
    : [],
);

/** Accepts a runtime permission dialog when it is the one in front. */
const acceptPermission = actions(() => {
  if (!inPermissionDialog()) return [];
  const clickable = permission.current.filter((n) => n.clickable && n.enabled);
  const preferred = clickable.filter(
    (n) =>
      /allow|while using/i.test(n.label ?? "") ||
      (n.resourceId ?? "").includes("permission_allow"),
  );
  const targets = preferred.length > 0 ? preferred : clickable;
  return targets.map((n) => ({ Tap: { node: n.id, label: short(n.label) } }));
});

/** Scrolls one of the app's scrollable nodes in the directions it reports. */
const scroll = actions(() =>
  inApp()
    ? nodes.current
        .filter((n) => n.scrollable)
        .flatMap((n) => {
          const dirs =
            n.scrollDirs && n.scrollDirs.length > 0
              ? n.scrollDirs
              : ["down", "up", "left", "right"];
          return dirs.map((direction) => ({
            Scroll: { node: n.id, direction, label: short(n.label) },
          }));
        })
    : [],
);

/** Names a new area: a few real ones, then whatever a person might type. */
const AREA_NAMES = ["desk", "kitchen counter", "floor by the door", "bathroom sink"];

const typeText = actions(() => {
  if (!inApp()) return [];
  const editable = nodes.current.filter((n) => n.editable && n.enabled);
  if (editable.length === 0) return [];
  const focused = editable.find((n) => n.focused);
  const into = focused ? {} : { into: { node: editable[0].id } };
  const typed = [
    ...AREA_NAMES.map((text) => ({
      TypeText: { text, ...into, replace: true },
    })),
    { TypeText: { text: string({ Regexp: "[A-Za-z][A-Za-z ]{0,11}" }), ...into, replace: true } },
  ];
  return focused ? [...typed, "ImeAction"] : typed;
});

/**
 * Answers a "not responding" dialog about another process: Close app where there is one, Wait
 * otherwise, so the screen comes back to this app instead of staying on the dialog.
 */
const clearSystemDialog = actions(() => {
  if (!systemDialogUp()) return [];
  const clickable = systemDialog.current.filter((n) => n.clickable && n.enabled);
  const close = clickable.filter((n) => /^close app$/i.test((n.label ?? "").trim()));
  const targets = close.length > 0 ? close : clickable;
  return targets.map((n) => ({ Tap: { node: n.id, label: short(n.label) } }));
});

/** Back, except from Home, where it would close the app. */
const back = actions(() => (inApp() && !onHome() ? ["Back"] : []));

/** Brings the app back if we ever leave it. */
const recoverApp = actions(() =>
  !inApp() && !inPermissionDialog() ? ["LaunchApp"] : [],
);

export const kemas = weighted([
  [20, clearSystemDialog],
  [10, tap],
  [10, acceptPermission],
  [10, recoverApp],
  [3, scroll],
  [2, typeText],
  [3, back],
]);
