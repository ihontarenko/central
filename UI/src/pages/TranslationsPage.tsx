import { useMemo, useState } from "react"
import { useForm } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { z } from "zod"
import { Languages, Plus, Save, Trash2 } from "lucide-react"
import { toast } from "sonner"
import { Card, CardContent } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog"
import { Form, FormControl, FormField, FormItem, FormLabel, FormMessage } from "@/components/ui/form"
import { PageHeader } from "@/components/PageHeader"
import { EmptyState } from "@/components/EmptyState"
import { SearchInput } from "@/components/SearchInput"
import { useDebouncedValue } from "@/hooks/useDebouncedValue"
import {
  useAddTranslationLanguage,
  useCreateTranslationKey,
  useDeleteTranslationKey,
  useDeleteTranslationLanguage,
  useTranslationEntries,
  useUpdateTranslationValue,
} from "@/api/translations"
import type { TranslationEntryResponse } from "@/api/types"

/** Grows as new products land here — free-text is still accepted (see the Select's item list). */
const KNOWN_APPLICATIONS = ["moneta", "innoventa", "central"]

const DEFAULT_LANGUAGE = "en"

/** RFC 7807 detail from the backend beats a generic toast, same convention as Moneta's AdminPage. */
function errorDetail(error: unknown, fallback: string): string {
  if (typeof error === "object" && error !== null && "response" in error) {
    const response = (error as { response?: { data?: { detail?: string } } }).response
    if (response?.data?.detail) {
      return response.data.detail
    }
  }
  return fallback
}

/** "nav.dashboard.title" groups under "nav", a bare "income" groups under "(ungrouped)". */
function groupPrefix(translationKey: string): string {
  const dotIndex = translationKey.indexOf(".")
  return dotIndex === -1 ? "(ungrouped)" : translationKey.slice(0, dotIndex)
}

/** English first (it's the fallback every other language exists relative to), then alphabetical. */
function sortLanguages(languages: string[]): string[] {
  return [...languages].sort((left, right) => {
    if (left === DEFAULT_LANGUAGE) return -1
    if (right === DEFAULT_LANGUAGE) return 1
    return left.localeCompare(right)
  })
}

const createKeyFormSchema = z.object({
  translationKey: z.string().min(1, "Key is required"),
  value: z.string().min(1, "English value is required"),
})

export function TranslationsPage() {
  const [application, setApplication] = useState(KNOWN_APPLICATIONS[0])
  const { data: translations, isLoading } = useTranslationEntries(application)
  const createTranslationKey = useCreateTranslationKey()
  const [isCreateDialogOpen, setIsCreateDialogOpen] = useState(false)
  const [search, setSearch] = useState("")
  const debouncedSearch = useDebouncedValue(search)

  const form = useForm<z.infer<typeof createKeyFormSchema>>({
    resolver: zodResolver(createKeyFormSchema),
    defaultValues: { translationKey: "", value: "" },
  })

  const handleCreate = form.handleSubmit((values) => {
    createTranslationKey.mutate(
      { application, translationKey: values.translationKey, value: values.value },
      {
        onSuccess: () => {
          toast.success(`${values.translationKey} created`)
          form.reset()
          setIsCreateDialogOpen(false)
        },
        onError: (error) => toast.error(errorDetail(error, "Could not create key")),
      },
    )
  })

  const groups = useMemo(() => {
    const filtered = (translations ?? []).filter((entry) =>
      entry.translationKey.toLowerCase().includes(debouncedSearch.trim().toLowerCase()),
    )
    const byPrefix = new Map<string, TranslationEntryResponse[]>()
    for (const entry of filtered) {
      const prefix = groupPrefix(entry.translationKey)
      const bucket = byPrefix.get(prefix) ?? []
      bucket.push(entry)
      byPrefix.set(prefix, bucket)
    }
    for (const bucket of byPrefix.values()) {
      bucket.sort((left, right) => left.translationKey.localeCompare(right.translationKey))
    }
    return [...byPrefix.entries()].sort(([left], [right]) => left.localeCompare(right))
  }, [translations, debouncedSearch])

  return (
    <>
      <PageHeader
        title="Translations"
        description="UI copy served through GET /api/translations?application=&lang= — edited here, consumed by every product's frontend."
        actions={
          <div className="flex items-center gap-2">
            {/* Plain buttons, not a Select — Radix's Popper positioning breaks under this app's
                body.style.zoom font-scale mechanism (same root cause as the sidebar switcher bug
                fixed earlier; AppearanceSettingsPage.tsx already established button-grids as the
                proven workaround for exactly this situation). */}
            <div className="flex items-center rounded-md border p-0.5">
              {KNOWN_APPLICATIONS.map((option) => (
                <Button
                  key={option}
                  type="button"
                  size="sm"
                  variant={application === option ? "default" : "ghost"}
                  className="h-7 px-2.5 text-xs"
                  onClick={() => setApplication(option)}
                >
                  {option}
                </Button>
              ))}
            </div>
            <Dialog open={isCreateDialogOpen} onOpenChange={setIsCreateDialogOpen}>
              <DialogTrigger asChild>
                <Button size="sm">
                  <Plus /> New key
                </Button>
              </DialogTrigger>
              <DialogContent>
                <DialogHeader>
                  <DialogTitle>New translation key</DialogTitle>
                </DialogHeader>
                <p className="-mt-2 text-xs text-muted-foreground">
                  Creates it in <span className="font-mono">{application}</span> with its English
                  value — the default every other language falls back to. Add more languages from
                  the key's row afterward.
                </p>
                <Form {...form}>
                  <form onSubmit={handleCreate} className="space-y-4">
                    <FormField
                      control={form.control}
                      name="translationKey"
                      render={({ field }) => (
                        <FormItem>
                          <FormLabel>Key</FormLabel>
                          <FormControl>
                            <Input placeholder="nav.translations" {...field} />
                          </FormControl>
                          <FormMessage />
                        </FormItem>
                      )}
                    />
                    <FormField
                      control={form.control}
                      name="value"
                      render={({ field }) => (
                        <FormItem>
                          <FormLabel>English</FormLabel>
                          <FormControl>
                            <Input {...field} />
                          </FormControl>
                          <FormMessage />
                        </FormItem>
                      )}
                    />
                    <DialogFooter>
                      <Button type="submit" disabled={createTranslationKey.isPending}>
                        {createTranslationKey.isPending ? "Creating…" : "Create key"}
                      </Button>
                    </DialogFooter>
                  </form>
                </Form>
              </DialogContent>
            </Dialog>
          </div>
        }
      />

      <div className="space-y-4">
        <SearchInput value={search} onChange={setSearch} placeholder="Search by key…" className="max-w-sm" />

        {isLoading && <p className="text-sm text-muted-foreground">Loading…</p>}

        {!isLoading && groups.length === 0 && (
          <EmptyState
            icon={Languages}
            title="No translation keys"
            message={`No keys yet for "${application}" — create one to get started.`}
          />
        )}

        {groups.map(([prefix, entries]) => (
          <Card key={prefix}>
            <CardContent className="space-y-3">
              <h2 className="font-mono text-xs font-semibold tracking-wide text-muted-foreground uppercase">
                {prefix}.*
              </h2>
              {entries.map((entry) => (
                <TranslationKeyBlock key={entry.translationKey} application={application} entry={entry} />
              ))}
            </CardContent>
          </Card>
        ))}
      </div>
    </>
  )
}

function TranslationKeyBlock({ application, entry }: { application: string; entry: TranslationEntryResponse }) {
  const deleteKey = useDeleteTranslationKey(application)
  const [isAddingLanguage, setIsAddingLanguage] = useState(false)

  const handleDeleteKey = () => {
    if (!window.confirm(`Delete translation key "${entry.translationKey}"? This removes every language.`)) {
      return
    }
    deleteKey.mutate(entry.translationKey, {
      onSuccess: () => toast.success(`${entry.translationKey} deleted`),
      onError: (error) => toast.error(errorDetail(error, "Could not delete key")),
    })
  }

  return (
    <div className="rounded-md border p-3">
      <div className="mb-2 flex items-center justify-between gap-2">
        <span className="font-mono text-xs">{entry.translationKey}</span>
        <div className="flex items-center gap-1">
          <Button variant="ghost" size="sm" onClick={() => setIsAddingLanguage((current) => !current)}>
            <Plus /> Language
          </Button>
          <Button variant="ghost" size="icon" onClick={handleDeleteKey} disabled={deleteKey.isPending}>
            <Trash2 />
          </Button>
        </div>
      </div>

      <div className="space-y-2">
        {sortLanguages(Object.keys(entry.values)).map((language) => (
          <TranslationLanguageRow
            key={language}
            application={application}
            translationKey={entry.translationKey}
            language={language}
            value={entry.values[language]}
            isOnlyLanguage={Object.keys(entry.values).length === 1}
          />
        ))}
      </div>

      {isAddingLanguage && (
        <AddLanguageForm
          application={application}
          translationKey={entry.translationKey}
          existingLanguages={Object.keys(entry.values)}
          onDone={() => setIsAddingLanguage(false)}
        />
      )}
    </div>
  )
}

function TranslationLanguageRow({
  application,
  translationKey,
  language,
  value,
  isOnlyLanguage,
}: {
  application: string
  translationKey: string
  language: string
  value: string
  isOnlyLanguage: boolean
}) {
  const updateValue = useUpdateTranslationValue(application, translationKey)
  const deleteLanguage = useDeleteTranslationLanguage(application, translationKey)
  const [draft, setDraft] = useState(value)
  const isDirty = draft !== value

  const handleSave = () => {
    updateValue.mutate(
      { language, value: draft },
      {
        onSuccess: () => toast.success(`${translationKey} (${language}) saved`),
        onError: (error) => toast.error(errorDetail(error, "Could not save value")),
      },
    )
  }

  const handleDelete = () => {
    if (!window.confirm(`Remove the "${language}" translation for "${translationKey}"?`)) {
      return
    }
    deleteLanguage.mutate(language, {
      onSuccess: () => toast.success(`${translationKey} (${language}) removed`),
      onError: (error) => toast.error(errorDetail(error, "Could not remove — the English fallback can't be deleted while other languages still exist")),
    })
  }

  return (
    <div className="flex items-center gap-2">
      <Badge variant={language === DEFAULT_LANGUAGE ? "default" : "outline"} className="w-14 shrink-0 justify-center uppercase">
        {language}
      </Badge>
      <Input value={draft} onChange={(event) => setDraft(event.target.value)} className="min-w-48" />
      <Button variant="ghost" size="icon" onClick={handleSave} disabled={!isDirty || updateValue.isPending}>
        <Save />
      </Button>
      <Button
        variant="ghost"
        size="icon"
        onClick={handleDelete}
        disabled={deleteLanguage.isPending || (language === DEFAULT_LANGUAGE && !isOnlyLanguage)}
        title={language === DEFAULT_LANGUAGE && !isOnlyLanguage ? "Remove the other languages first" : undefined}
      >
        <Trash2 />
      </Button>
    </div>
  )
}

function AddLanguageForm({
  application,
  translationKey,
  existingLanguages,
  onDone,
}: {
  application: string
  translationKey: string
  existingLanguages: string[]
  onDone: () => void
}) {
  const addLanguage = useAddTranslationLanguage(application, translationKey)
  const [language, setLanguage] = useState("")
  const [value, setValue] = useState("")

  const handleAdd = () => {
    const normalizedLanguage = language.trim().toLowerCase()
    if (!normalizedLanguage || !value.trim()) {
      toast.error("Language code and value are both required")
      return
    }
    if (existingLanguages.includes(normalizedLanguage)) {
      toast.error(`"${normalizedLanguage}" already exists for this key — edit it above instead`)
      return
    }
    addLanguage.mutate(
      { language: normalizedLanguage, value },
      {
        onSuccess: () => {
          toast.success(`${translationKey} (${normalizedLanguage}) added`)
          setLanguage("")
          setValue("")
          onDone()
        },
        onError: (error) => toast.error(errorDetail(error, "Could not add language")),
      },
    )
  }

  return (
    <div className="mt-2 flex items-center gap-2 border-t pt-2">
      <Input
        value={language}
        onChange={(event) => setLanguage(event.target.value)}
        placeholder="uk"
        className="w-14 shrink-0 uppercase"
        maxLength={8}
      />
      <Input value={value} onChange={(event) => setValue(event.target.value)} placeholder="Value" className="min-w-48" />
      <Button variant="ghost" size="icon" onClick={handleAdd} disabled={addLanguage.isPending}>
        <Save />
      </Button>
    </div>
  )
}
