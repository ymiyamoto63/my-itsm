export const requirement = (id: string, behavior?: string) => ({
  annotation: {
    type: 'requirement',
    description: behavior === undefined ? id : `${id} ${behavior}`,
  },
})
