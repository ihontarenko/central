import { Languages } from "lucide-react"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { PageHeader } from "@/components/PageHeader"
import { useLanguage } from "@/context/LanguageContext"

// Deliberately minimal — no aggregates or charts to show yet, this is a shared-platform service
// whose only real screen so far is Translations. Grows a real overview once there's more than one
// tenant to summarize (see PLAN.md's "Future tenants").
export function DashboardPage() {
  const { t } = useLanguage()

  return (
    <>
      <PageHeader
        title={t("dashboard.title", "Dashboard")}
        description={t("dashboard.subtitle", "Innoventa Central — shared platform services")}
      />
      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Languages className="size-5 text-muted-foreground" />
            <CardTitle>Welcome to Innoventa Central</CardTitle>
          </div>
          <CardDescription>
            The shared-platform bucket for Innoventa, Moneta, and whatever joins them later. First
            tenant: translations, moved out of Moneta's own backend.
          </CardDescription>
        </CardHeader>
        <CardContent className="text-sm text-muted-foreground">
          Manage shared UI copy under Translations in the sidebar.
        </CardContent>
      </Card>
    </>
  )
}
