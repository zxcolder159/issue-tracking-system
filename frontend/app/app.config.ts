export default defineAppConfig({
  ui: {
    colors: {
      primary: 'teal',
      neutral: 'zinc',
      success: 'emerald',
      warning: 'amber',
      error: 'rose',
    },
    table: {
      slots: {
        root: 'min-h-0 rounded-lg border border-default',
        th: 'bg-muted py-3 font-medium text-toned',
        td: 'py-3 text-toned',
        tr: 'data-[selectable=true]:cursor-pointer',
        tbody: '[&>tr]:data-[selectable=true]:hover:bg-primary/5',
      },
    },
  },
})
