import { declareValuePlugin, PluginKind } from '@stryker-mutator/api/plugin'

const VUE_MACROS = new Set(['defineProps', 'withDefaults', 'defineEmits', 'defineModel'])

function isMacroCall(node) {
  return node?.type === 'CallExpression' && VUE_MACROS.has(node.callee.name)
}

function containsMacroCall(path) {
  if (path.isCallExpression()) return isMacroCall(path.node)
  if (path.isExpressionStatement()) return isMacroCall(path.node.expression)
  if (path.isVariableDeclaration()) return path.node.declarations.some((declaration) => isMacroCall(declaration.init))
  return false
}

export const strykerPlugins = [
  declareValuePlugin(PluginKind.Ignore, 'vue-macros', {
    shouldIgnore(path) {
      if (containsMacroCall(path)) {
        return 'Vue compiler macros are hoisted out of setup(), so they cannot be mutated'
      }
    },
  }),
]
