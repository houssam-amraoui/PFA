import { useMemo, useRef, useState } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { ArrowRight, Bell, CheckCheck, Sparkles } from "lucide-react";
import { authApi, ApiError } from "./auth-api";
import {
  emailRule,
  nameRule,
  passwordRule,
  requiredPassword,
  routeRole,
  signInDestination,
} from "./auth";
import { useAuth } from "./auth-session";
import { type Role } from "./data";
import { useDemo } from "./store";
import {
  Badge,
  Button,
  Card,
  EditorForm,
  Empty,
  Notice,
  PageHeader,
  type Field,
} from "./ui";

const messageFor = (error: unknown) => {
  if (!(error instanceof ApiError))
    return "The service is unavailable. Please try again.";
  switch (error.code) {
    case "EMAIL_IN_USE":
      return "This email is already in use. Sign in or use another email.";
    case "INVALID_CREDENTIALS":
      return "The email or password is incorrect.";
    case "CURRENT_PASSWORD_INVALID":
      return "The current password is incorrect.";
    case "INVALID_TOKEN":
      return "This link is invalid, expired, or already used.";
    case "VERIFICATION_DISABLED":
      return "Email verification is not enabled. You can sign in.";
    case "CSRF_FAILED":
      return "Your secure form session expired. Please try again.";
    case "RATE_LIMITED":
      return error.retryAfterSeconds
        ? `Too many attempts. Try again in ${error.retryAfterSeconds} seconds.`
        : "Too many attempts. Please try again later.";
    default:
      return error.message;
  }
};

export function Notifications({ role }: { role: Role }) {
  const { read, setRead } = useDemo();
  const [unreadOnly, setUnreadOnly] = useState(false);
  const items =
    role === "candidate"
      ? [
          { id: "c1", title: "Your next conversation is waiting", description: "Atlas Technologies invited you to an interview on 24 September.", path: "interviews/1", date: "Today, 09:30" },
          { id: "c2", title: "Your application is moving forward", description: "Nova Digital is reviewing your Full Stack Developer application.", path: "applications/2", date: "Yesterday, 14:20" },
        ]
      : role === "admin"
        ? [{ id: "a1", title: "Company ready for review", description: "Review the sample company information for Atlas Technologies.", path: "companies/1", date: "Today, 09:30" }]
        : [
            { id: "r1", title: "Meet your next candidate", description: "Amine Bennani applied for Backend Java Developer.", path: "applications/1", date: "Today, 09:30" },
            { id: "r2", title: "Your upcoming conversation", description: "Technical interview with Amine Bennani on 24 September.", path: "interviews/1", date: "Yesterday, 14:20" },
          ];
  return (
    <>
      <PageHeader title="You’re in the loop" subtitle="Your updates, invitations, and next steps." action={<Button variant="secondary" onClick={() => setRead([...new Set([...read, ...items.map((item) => item.id)])])}><CheckCheck size={17} />Mark all as read</Button>} />
      <label className="checkbox-line"><input type="checkbox" checked={unreadOnly} onChange={(event) => setUnreadOnly(event.target.checked)} />Unread only</label>
      <div className="stack">
        {items.filter((item) => !unreadOnly || !read.includes(item.id)).map((item) => (
          <Card key={item.id}><div className="record-row"><span className="file-icon"><Bell size={20} /></span><div className="grow"><h3><Link to={`/${role}/${item.path}`} onClick={() => setRead([...read, item.id])}>{item.title}</Link></h3><p>{item.description}</p><span className="caption muted">{item.date}</span></div><Badge>{read.includes(item.id) ? "Read" : "Unread"}</Badge>{!read.includes(item.id) && <Button variant="ghost" onClick={() => setRead([...read, item.id])}>Mark as read</Button>}</div></Card>
        ))}
      </div>
      {unreadOnly && items.every((item) => read.includes(item.id)) && <Empty title="You’re all caught up" description="There are no unread notifications." />}
    </>
  );
}

export function Settings({ role }: { role: Role }) {
  const { notify } = useDemo();
  const { logout, clearSession, config } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const password = useMemo(() => passwordRule(config), [config]);
  return (
    <>
      <PageHeader title="Account settings" subtitle="A few details to make this space your own." />
      <Card className="form-card">
        <h2>Password</h2>
        <Notice>A successful password change securely ends every active session. You’ll need to sign in again.</Notice>
        {error && <Notice danger>{error}</Notice>}
        <EditorForm
          fields={[
            { name: "current", label: "Current password", type: "password", required: true, rule: requiredPassword, autoComplete: "current-password" },
            { name: "password", label: "New password", type: "password", required: true, rule: password, help: `At least ${config?.passwordMinCharacters ?? 12} characters; at most ${config?.passwordMaxUtf8Bytes ?? 72} UTF-8 bytes.` },
            { name: "confirmPassword", label: "Confirm new password", type: "password", required: true, rule: requiredPassword },
          ]}
          cancelTo={`/${role}/dashboard`}
          submit="Change password"
          validate={(values, context) => {
            if (values.current === values.password)
              context.addIssue({ code: "custom", path: ["password"], message: "Choose a password different from your current password." });
          }}
          onSave={async (values) => {
            setError("");
            try {
              await authApi.changePassword(values.current, values.password);
              clearSession();
              notify("Password changed. Sign in again with your new password.");
              navigate("/sign-in", { replace: true });
            } catch (requestError) {
              setError(messageFor(requestError));
            }
          }}
        />
      </Card>
      <div className="spaced"><Button variant="secondary" onClick={async () => { await logout(); notify("You have signed out."); navigate("/sign-in", { replace: true }); }}>Sign out</Button></div>
    </>
  );
}

export function Auth({ screen }: { screen: "sign-in" | "register" | "verify" | "forgot-password" | "reset-password" }) {
  const [params] = useSearchParams();
  const { config, configError, expired, login, clearSession } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const { notify } = useDemo();
  const [accountType, setAccountType] = useState<"CANDIDATE" | "COMPANY">("CANDIDATE");
  const [sent, setSent] = useState(false);
  const [terms, setTerms] = useState(false);
  const termsRef = useRef<HTMLInputElement>(null);
  const [error, setError] = useState("");
  const password = useMemo(() => passwordRule(config), [config]);
  const title = { "sign-in": "Your next chapter starts here.", register: "Make room for what’s next.", verify: "One more step. You’re nearly there.", "forgot-password": "Let’s get you back in.", "reset-password": "A fresh start for your account." }[screen];
  const fields: Field[] = screen === "register"
    ? [
        { name: "firstName", label: "First name", required: true, rule: nameRule, autoComplete: "given-name" },
        { name: "lastName", label: "Last name", required: true, rule: nameRule, autoComplete: "family-name" },
        { name: "email", label: "Email address", type: "email", required: true, rule: emailRule, autoComplete: "email" },
        { name: "password", label: "Password", type: "password", required: true, rule: password, help: `At least ${config?.passwordMinCharacters ?? 12} characters; at most ${config?.passwordMaxUtf8Bytes ?? 72} UTF-8 bytes.` },
        { name: "confirmPassword", label: "Confirm password", type: "password", required: true, rule: requiredPassword },
      ]
    : screen === "reset-password"
      ? [
          { name: "password", label: "New password", type: "password", required: true, rule: password, help: `At least ${config?.passwordMinCharacters ?? 12} characters; at most ${config?.passwordMaxUtf8Bytes ?? 72} UTF-8 bytes.` },
          { name: "confirmPassword", label: "Confirm password", type: "password", required: true, rule: requiredPassword },
        ]
      : screen === "forgot-password"
        ? [{ name: "email", label: "Email address", type: "email", required: true, rule: emailRule, autoComplete: "email" }]
        : [
            { name: "email", label: "Email address", type: "email", required: true, rule: emailRule, autoComplete: "username" },
            { name: "password", label: "Password", type: "password", required: true, rule: requiredPassword, autoComplete: "current-password" },
          ];
  return (
    <div className="auth-layout">
      <aside className="auth-story"><Link className="brand" to="/"><span className="brand-mark"><Sparkles size={21} /></span>Recruit<span>AI</span></Link><div><span className="eyebrow">PEOPLE. POTENTIAL. POSSIBILITY.</span><h1>Find the work<br />that fits you.</h1><p>Make meaningful connections between what you bring and what comes next.</p><div className="auth-proof"><span className="avatar">AB</span><span className="avatar">SE</span><span className="avatar">YA</span><span>A better way to find your next step.</span></div></div><small>Thoughtful matching. Human possibilities.</small></aside>
      <main className="auth-main">
        <Badge tone="brand">RecruitAI</Badge><h1 tabIndex={-1}>{title}</h1><p className="muted">{screen === "sign-in" ? "Welcome back. Sign in to your workspace." : "Enter your details to continue."}</p>
        {screen === "sign-in" && expired && <Notice>Your session expired. Sign in again to continue.</Notice>}
        {configError && (screen === "register" || screen === "reset-password") && <Notice danger>Account configuration is temporarily unavailable. Please try again.</Notice>}
        {screen === "verify" ? <Verification /> : screen === "reset-password" && !params.get("token") ? <Notice danger>This reset link is missing. <Link to="/forgot-password">Request another reset link</Link></Notice> : sent ? <Notice>If an eligible account exists, reset instructions have been sent. <Link to="/sign-in">Return to sign in</Link></Notice> : (
          <>
            {screen === "register" && <label className="field">Account type<select value={accountType} onChange={(event) => setAccountType(event.target.value as "CANDIDATE" | "COMPANY")}><option value="CANDIDATE">Candidate</option><option value="COMPANY">Company administrator</option></select></label>}
            {error && <Notice danger>{error}</Notice>}
            {screen === "register" && <p className="caption muted">Company accounts start as company administrators. Recruiters join by invitation. Registration does not sign you in.</p>}
            <EditorForm
              fields={fields}
              submit={screen === "register" ? "Create account" : screen === "forgot-password" ? "Send reset instructions" : screen === "reset-password" ? "Save password" : "Sign in"}
              cancelTo="/"
              footer={screen === "register" && <label className="checkbox-line"><input type="checkbox" ref={termsRef} checked={terms} onChange={(event) => setTerms(event.target.checked)} />I accept the current terms of service.</label>}
              onSave={async (values) => {
                setError("");
                try {
                  if (screen === "register") {
                    if (!terms) { setError("Please accept the terms to continue."); termsRef.current?.focus(); return; }
                    if (!config) { setError("Account configuration is temporarily unavailable. Please try again."); return; }
                    const result = await authApi.register({ firstName: values.firstName, lastName: values.lastName, email: values.email, password: values.password, accountType, termsAccepted: true, termsVersion: config.termsVersion });
                    notify("Your account was created. Sign in to continue.");
                    navigate(result.nextStep === "VERIFY_EMAIL" ? `/verify?verification=enabled&email=${encodeURIComponent(values.email)}` : "/sign-in", { replace: true });
                  } else if (screen === "forgot-password") {
                    await authApi.forgotPassword(values.email); setSent(true);
                  } else if (screen === "reset-password") {
                    await authApi.resetPassword(params.get("token")!, values.password); clearSession(); notify("Password reset complete. Sign in with your new password."); navigate("/sign-in", { replace: true });
                  } else {
                    const session = await login(values.email, values.password);
                    const role = routeRole(session.user.role);
                    navigate(session.setupRequired && role === "company-admin" ? "/company-admin/company/new" : signInDestination(location.state, role), { replace: true });
                  }
                } catch (requestError) {
                  if (requestError instanceof ApiError && requestError.code === "VERIFICATION_REQUIRED") { navigate(`/verify?verification=enabled&email=${encodeURIComponent(values.email)}`); return; }
                  setError(messageFor(requestError));
                }
              }}
            />
            {screen === "sign-in" && <div className="auth-links"><Link to="/forgot-password">Forgot password?</Link><Link to="/register">Create an account<ArrowRight size={14} /></Link></div>}
          </>
        )}
      </main>
    </div>
  );
}

function Verification() {
  const [params] = useSearchParams();
  const { config } = useAuth();
  const [pending, setPending] = useState(false);
  const [verified, setVerified] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const token = params.get("token");
  const enabled = config?.emailVerificationEnabled ?? params.get("verification") === "enabled";
  return (
    <Card>
      <h2>{!enabled ? "Verification is not required" : verified ? "Account verified" : "Check your inbox"}</h2>
      {!enabled ? <p>Email verification is disabled. You can sign in.</p> : verified ? <Notice>Your email is verified. Sign in to continue.</Notice> : <>
        <p>Use the verification link sent to your email address. If it expired, request another below.</p>
        {error && <Notice danger>{error}</Notice>}{message && <Notice>{message}</Notice>}
        {token && <Button disabled={pending} onClick={async () => { setError(""); setPending(true); try { await authApi.verifyEmail(token); setVerified(true); } catch (requestError) { setError(messageFor(requestError)); } finally { setPending(false); } }}>Confirm account</Button>}
        {pending && <p role="status">Please wait…</p>}
        <EditorForm fields={[{ name: "email", label: "Email address", type: "email", required: true, rule: emailRule, autoComplete: "email", value: params.get("email") ?? "" }]} submit="Resend verification" cancelTo="/sign-in" onSave={async (values) => { setError(""); try { await authApi.resendVerification(values.email); setMessage("If an eligible account exists, a verification link has been sent."); } catch (requestError) { setError(messageFor(requestError)); } }} />
      </>}
      <div className="spaced"><Link to="/sign-in">Return to sign in</Link></div>
    </Card>
  );
}
