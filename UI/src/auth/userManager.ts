import { UserManager, WebStorageStateStore } from "oidc-client-ts"

/**
 * A public client (no secret) authenticating against Identity via Authorization Code + PKCE —
 * see Identity/CLAUDE.md's "Architecture" section for why moneta is registered that way. Innoventa
 * Central registers its own third client (identity.clients.central, see Central/PLAN.md's "Security
 * Model" section) rather than reusing Innoventa's or Moneta's.
 * Exported as a standalone instance (rather than only living inside <AuthProvider>) so the axios
 * request interceptor in api/httpClient.ts can read the current access token outside React.
 */
export const userManager = new UserManager({
  authority: import.meta.env.VITE_IDENTITY_ISSUER ?? "http://localhost:9090",
  client_id: import.meta.env.VITE_IDENTITY_CLIENT_ID ?? "innoventa_central-web",
  redirect_uri: `${window.location.origin}/login/oauth2/code/identity`,
  post_logout_redirect_uri: window.location.origin,
  response_type: "code",
  scope: "openid profile email",
  userStore: new WebStorageStateStore({ store: window.localStorage }),
  automaticSilentRenew: true,
})
