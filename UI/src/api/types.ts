/**
 * Mirrors Central/BE's translation DTOs exactly (see `TranslationService`/`AdminTranslationController`).
 * `language` is a free-text code (en, uk, pl, …), not a fixed set — any language can be added per
 * key without a frontend change either.
 */
export interface TranslationEntryResponse {
  application: string
  translationKey: string
  values: Record<string, string>
}

export interface TranslationRowResponse {
  application: string
  translationKey: string
  language: string
  value: string
}

export interface CreateTranslationKeyRequest {
  application: string
  translationKey: string
  value: string
}

export interface AddTranslationLanguageRequest {
  language: string
  value: string
}

export interface UpdateTranslationValueRequest {
  value: string
}

/**
 * Mirrors Central/BE's AI provider DTOs exactly (see `AiProviderConfigurationService`/
 * `AiProviderAdminController`). `apiKey` never round-trips back from the server — `hasApiKey` is
 * all a caller gets to know one is set.
 */
export type AiProvider = "ANTHROPIC" | "OPENAI"

export interface AiProviderConfigurationResponse {
  id: string
  application: string
  provider: AiProvider
  apiUrl: string | null
  model: string
  maxTokens: number
  active: boolean
  hasApiKey: boolean
  createdAt: string
  updatedAt: string
}

export interface UpsertAiProviderConfigurationRequest {
  application: string
  provider: AiProvider
  apiKey?: string
  apiUrl?: string
  model: string
  maxTokens: number
}
