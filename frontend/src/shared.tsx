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
import { formatMessage, messages } from "./messages";

const messageFor = (error: unknown) => {
  if (!(error instanceof ApiError))
    return messages.auth.unavailable;
  switch (error.code) {
    case "EMAIL_IN_USE":
      return messages.auth.emailInUse;
    case "INVALID_CREDENTIALS":
      return messages.auth.invalidCredentials;
    case "CURRENT_PASSWORD_INVALID":
      return messages.auth.currentPasswordInvalid;
    case "INVALID_TOKEN":
      return messages.auth.invalidToken;
    case "VERIFICATION_DISABLED":
      return messages.auth.verificationDisabled;
    case "CSRF_FAILED":
      return messages.auth.csrfExpired;
    case "RATE_LIMITED":
      return error.retryAfterSeconds
        ? formatMessage(messages.auth.rateLimitedSeconds, {
            seconds: error.retryAfterSeconds,
          })
        : messages.auth.rateLimited;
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
          { id: "c1", title: messages.notifications.samples.candidateInterviewTitle, description: messages.notifications.samples.candidateInterviewDescription, path: "interviews/1", date: messages.notifications.samples.today },
          { id: "c2", title: messages.notifications.samples.candidateApplicationTitle, description: messages.notifications.samples.candidateApplicationDescription, path: "applications/2", date: messages.notifications.samples.yesterday },
        ]
      : role === "admin"
        ? [{ id: "a1", title: messages.notifications.samples.adminCompanyTitle, description: messages.notifications.samples.adminCompanyDescription, path: "companies/1", date: messages.notifications.samples.today }]
        : [
            { id: "r1", title: messages.notifications.samples.recruiterApplicationTitle, description: messages.notifications.samples.recruiterApplicationDescription, path: "applications/1", date: messages.notifications.samples.today },
            { id: "r2", title: messages.notifications.samples.recruiterInterviewTitle, description: messages.notifications.samples.recruiterInterviewDescription, path: "interviews/1", date: messages.notifications.samples.yesterday },
          ];
  return (
    <>
      <PageHeader title={messages.notifications.title} subtitle={messages.notifications.subtitle} action={<Button variant="secondary" onClick={() => setRead([...new Set([...read, ...items.map((item) => item.id)])])}><CheckCheck size={17} />{messages.notifications.markAllRead}</Button>} />
      <label className="checkbox-line"><input type="checkbox" checked={unreadOnly} onChange={(event) => setUnreadOnly(event.target.checked)} />{messages.notifications.unreadOnly}</label>
      <div className="stack">
        {items.filter((item) => !unreadOnly || !read.includes(item.id)).map((item) => (
          <Card key={item.id}><div className="record-row"><span className="file-icon"><Bell size={20} /></span><div className="grow"><h3><Link to={`/${role}/${item.path}`} onClick={() => setRead([...read, item.id])}>{item.title}</Link></h3><p>{item.description}</p><span className="caption muted">{item.date}</span></div><Badge>{read.includes(item.id) ? messages.notifications.read : messages.notifications.unread}</Badge>{!read.includes(item.id) && <Button variant="ghost" onClick={() => setRead([...read, item.id])}>{messages.notifications.markRead}</Button>}</div></Card>
        ))}
      </div>
      {unreadOnly && items.every((item) => read.includes(item.id)) && <Empty title={messages.notifications.emptyTitle} description={messages.notifications.emptyDescription} />}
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
      <PageHeader title={messages.settings.title} subtitle={messages.settings.subtitle} />
      <Card className="form-card">
        <h2>{messages.settings.password}</h2>
        <Notice>{messages.settings.passwordNotice}</Notice>
        {error && <Notice danger>{error}</Notice>}
        <EditorForm
          fields={[
            { name: "current", label: messages.auth.fields.currentPassword, type: "password", required: true, rule: requiredPassword, autoComplete: "current-password" },
            { name: "password", label: messages.auth.fields.newPassword, type: "password", required: true, rule: password, help: formatMessage(messages.auth.passwordGuidance, { min: config?.passwordMinCharacters ?? 12, max: config?.passwordMaxUtf8Bytes ?? 72 }) },
            { name: "confirmPassword", label: messages.auth.fields.confirmNewPassword, type: "password", required: true, rule: requiredPassword },
          ]}
          cancelTo={`/${role}/dashboard`}
          submit={messages.settings.changePassword}
          validate={(values, context) => {
            if (values.current === values.password)
              context.addIssue({ code: "custom", path: ["password"], message: messages.settings.chooseDifferentPassword });
          }}
          onSave={async (values) => {
            setError("");
            try {
              await authApi.changePassword(values.current, values.password);
              clearSession();
              notify(messages.settings.passwordChanged);
              navigate("/sign-in", { replace: true });
            } catch (requestError) {
              setError(messageFor(requestError));
            }
          }}
        />
      </Card>
      <div className="spaced"><Button variant="secondary" onClick={async () => { await logout(); notify(messages.settings.signedOut); navigate("/sign-in", { replace: true }); }}>{messages.settings.signOut}</Button></div>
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
  const title = {
    "sign-in": messages.auth.titles.signIn,
    register: messages.auth.titles.register,
    verify: messages.auth.titles.verify,
    "forgot-password": messages.auth.titles.forgotPassword,
    "reset-password": messages.auth.titles.resetPassword,
  }[screen];
  const fields: Field[] = screen === "register"
    ? [
        { name: "firstName", label: messages.auth.fields.firstName, required: true, rule: nameRule, autoComplete: "given-name" },
        { name: "lastName", label: messages.auth.fields.lastName, required: true, rule: nameRule, autoComplete: "family-name" },
        { name: "email", label: messages.auth.fields.email, type: "email", required: true, rule: emailRule, autoComplete: "email" },
        { name: "password", label: messages.auth.fields.password, type: "password", required: true, rule: password, help: formatMessage(messages.auth.passwordGuidance, { min: config?.passwordMinCharacters ?? 12, max: config?.passwordMaxUtf8Bytes ?? 72 }) },
        { name: "confirmPassword", label: messages.auth.fields.confirmPassword, type: "password", required: true, rule: requiredPassword },
      ]
    : screen === "reset-password"
      ? [
          { name: "password", label: messages.auth.fields.newPassword, type: "password", required: true, rule: password, help: formatMessage(messages.auth.passwordGuidance, { min: config?.passwordMinCharacters ?? 12, max: config?.passwordMaxUtf8Bytes ?? 72 }) },
          { name: "confirmPassword", label: messages.auth.fields.confirmPassword, type: "password", required: true, rule: requiredPassword },
        ]
      : screen === "forgot-password"
        ? [{ name: "email", label: messages.auth.fields.email, type: "email", required: true, rule: emailRule, autoComplete: "email" }]
        : [
            { name: "email", label: messages.auth.fields.email, type: "email", required: true, rule: emailRule, autoComplete: "username" },
            { name: "password", label: messages.auth.fields.password, type: "password", required: true, rule: requiredPassword, autoComplete: "current-password" },
          ];
  return (
    <div className="auth-layout">
      <aside className="auth-story"><Link className="brand" to="/" aria-label={messages.shell.brand}><span className="brand-mark"><Sparkles size={21} /></span>{messages.shell.brand.slice(0, -2)}<span>{messages.shell.brand.slice(-2)}</span></Link><div><span className="eyebrow">{messages.auth.storyEyebrow}</span><h1>{messages.auth.storyTitle}</h1><p>{messages.auth.storyDescription}</p><div className="auth-proof"><span className="avatar">AB</span><span className="avatar">SE</span><span className="avatar">YA</span><span>{messages.auth.storyProof}</span></div></div><small>{messages.auth.storyFooter}</small></aside>
      <main className="auth-main">
        <Badge tone="brand">{messages.shell.brand}</Badge><h1 tabIndex={-1}>{title}</h1><p className="muted">{screen === "sign-in" ? messages.auth.welcomeBack : messages.auth.enterDetails}</p>
        {screen === "sign-in" && expired && <Notice>{messages.auth.sessionExpired}</Notice>}
        {configError && (screen === "register" || screen === "reset-password") && <Notice danger>{messages.auth.configUnavailable}</Notice>}
        {screen === "verify" ? <Verification /> : screen === "reset-password" && !params.get("token") ? <Notice danger>{messages.auth.resetLinkMissing} <Link to="/forgot-password">{messages.auth.requestReset}</Link></Notice> : sent ? <Notice>{messages.auth.resetSent} <Link to="/sign-in">{messages.auth.returnToSignIn}</Link></Notice> : (
          <>
            {screen === "register" && <label className="field">{messages.auth.accountType}<select value={accountType} onChange={(event) => setAccountType(event.target.value as "CANDIDATE" | "COMPANY")}><option value="CANDIDATE">{messages.auth.candidate}</option><option value="COMPANY">{messages.auth.companyAdmin}</option></select></label>}
            {error && <Notice danger>{error}</Notice>}
            {screen === "register" && <p className="caption muted">{messages.auth.registrationHelp}</p>}
            <EditorForm
              fields={fields}
              submit={screen === "register" ? messages.auth.submit.register : screen === "forgot-password" ? messages.auth.submit.forgotPassword : screen === "reset-password" ? messages.auth.submit.resetPassword : messages.auth.submit.signIn}
              cancelTo="/"
              footer={screen === "register" && <label className="checkbox-line"><input type="checkbox" ref={termsRef} checked={terms} onChange={(event) => setTerms(event.target.checked)} />{messages.auth.acceptTerms}</label>}
              onSave={async (values) => {
                setError("");
                try {
                  if (screen === "register") {
                    if (!terms) { setError(messages.auth.acceptTermsError); termsRef.current?.focus(); return; }
                    if (!config) { setError(messages.auth.configUnavailable); return; }
                    const result = await authApi.register({ firstName: values.firstName, lastName: values.lastName, email: values.email, password: values.password, accountType, termsAccepted: true, termsVersion: config.termsVersion });
                    notify(messages.auth.accountCreated);
                    navigate(result.nextStep === "VERIFY_EMAIL" ? `/verify?verification=enabled&email=${encodeURIComponent(values.email)}` : "/sign-in", { replace: true });
                  } else if (screen === "forgot-password") {
                    await authApi.forgotPassword(values.email); setSent(true);
                  } else if (screen === "reset-password") {
                    await authApi.resetPassword(params.get("token")!, values.password); clearSession(); notify(messages.auth.passwordReset); navigate("/sign-in", { replace: true });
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
            {screen === "sign-in" && <div className="auth-links"><Link to="/forgot-password">{messages.auth.forgotPassword}</Link><Link to="/register">{messages.auth.createAccountLink}<ArrowRight size={14} /></Link></div>}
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
      <h2>{!enabled ? messages.auth.verificationNotRequired : verified ? messages.auth.accountVerified : messages.auth.checkInbox}</h2>
      {!enabled ? <p>{messages.auth.verificationDisabledDetail}</p> : verified ? <Notice>{messages.auth.verifiedDetail}</Notice> : <>
        <p>{messages.auth.verificationInstructions}</p>
        {error && <Notice danger>{error}</Notice>}{message && <Notice>{message}</Notice>}
        {token && <Button disabled={pending} onClick={async () => { setError(""); setPending(true); try { await authApi.verifyEmail(token); setVerified(true); } catch (requestError) { setError(messageFor(requestError)); } finally { setPending(false); } }}>{messages.auth.confirmAccount}</Button>}
        {pending && <p role="status">{messages.common.loading}</p>}
        <EditorForm fields={[{ name: "email", label: messages.auth.fields.email, type: "email", required: true, rule: emailRule, autoComplete: "email", value: params.get("email") ?? "" }]} submit={messages.auth.resendVerification} cancelTo="/sign-in" onSave={async (values) => { setError(""); try { await authApi.resendVerification(values.email); setMessage(messages.auth.verificationSent); } catch (requestError) { setError(messageFor(requestError)); } }} />
      </>}
      <div className="spaced"><Link to="/sign-in">{messages.auth.returnToSignIn}</Link></div>
    </Card>
  );
}
