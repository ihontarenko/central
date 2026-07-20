import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { httpClient } from "@/api/httpClient"
import type {
  AddTranslationLanguageRequest,
  CreateTranslationKeyRequest,
  TranslationEntryResponse,
  TranslationRowResponse,
  UpdateTranslationValueRequest,
} from "@/api/types"

// ---- Public read contract ---------------------------------------------------
// GET /api/translations?application=&lang= — flat Map<string, string>, no wrapper DTO. This is the
// one contract every consumer (this app's own LanguageContext, Moneta's, eventually Innoventa's)
// must keep working exactly as-is — see Central/PLAN.md's "Data migration" section.

export function fetchTranslations(application: string, language: string) {
  return httpClient
    .get<Record<string, string>>("/translations", { params: { application, lang: language } })
    .then((response) => response.data)
}

export function useTranslations(application: string, language: string) {
  return useQuery({
    queryKey: ["translations", application, language],
    queryFn: () => fetchTranslations(application, language),
    staleTime: Infinity,
  })
}

// ---- Management (this app's own screen) --------------------------------------
// Two-step editorial workflow: create a key with its English (fallback/default) value, then add
// any other language to it separately. Write endpoints require this app's own innoventa_central
// audience token — read-only consumers never call these, they call fetchTranslations above instead.

export function useTranslationEntries(application: string) {
  return useQuery({
    queryKey: ["translations", "entries", application],
    queryFn: () =>
      httpClient
        .get<TranslationEntryResponse[]>("/admin/translations", { params: { application } })
        .then((response) => response.data),
  })
}

export function useCreateTranslationKey() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (request: CreateTranslationKeyRequest) =>
      httpClient.post<TranslationEntryResponse>("/admin/translations", request).then((response) => response.data),
    onSuccess: (_data, request) => {
      void queryClient.invalidateQueries({ queryKey: ["translations", "entries", request.application] })
    },
  })
}

export function useAddTranslationLanguage(application: string, translationKey: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (request: AddTranslationLanguageRequest) =>
      httpClient
        .post<TranslationEntryResponse>(
          `/admin/translations/${encodeURIComponent(application)}/${encodeURIComponent(translationKey)}/languages`,
          request,
        )
        .then((response) => response.data),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["translations", "entries", application] })
    },
  })
}

export function useUpdateTranslationValue(application: string, translationKey: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ language, value }: { language: string; value: string }) =>
      httpClient
        .put<TranslationRowResponse>(
          `/admin/translations/${encodeURIComponent(application)}/${encodeURIComponent(translationKey)}/${encodeURIComponent(language)}`,
          { value } satisfies UpdateTranslationValueRequest,
        )
        .then((response) => response.data),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["translations", "entries", application] })
    },
  })
}

export function useDeleteTranslationLanguage(application: string, translationKey: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (language: string) =>
      httpClient.delete(
        `/admin/translations/${encodeURIComponent(application)}/${encodeURIComponent(translationKey)}/${encodeURIComponent(language)}`,
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["translations", "entries", application] })
    },
  })
}

export function useDeleteTranslationKey(application: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (translationKey: string) =>
      httpClient.delete(`/admin/translations/${encodeURIComponent(application)}/${encodeURIComponent(translationKey)}`),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["translations", "entries", application] })
    },
  })
}
