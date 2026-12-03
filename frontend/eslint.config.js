// @ts-check
const eslint = require('@eslint/js');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');

module.exports = tseslint.config(
	{
		ignores: ['dist/**', 'coverage/**', '.angular/**', 'node_modules/**'],
	},
	{
		files: ['**/*.ts'],
		extends: [
			eslint.configs.recommended,
			...tseslint.configs.recommended,
			...angular.configs.tsRecommended,
		],
		processor: angular.processInlineTemplates,
		rules: {
			// Violações críticas: quebram o pipeline de CI
			'no-debugger': 'error',
			'no-dupe-keys': 'error',
			'no-duplicate-case': 'error',
			'no-unreachable': 'error',
			'no-const-assign': 'error',
			'@angular-eslint/no-empty-lifecycle-method': 'error',
			'@angular-eslint/use-lifecycle-interface': 'error',
			'@typescript-eslint/no-duplicate-enum-values': 'error',
			'@typescript-eslint/no-extra-non-null-assertion': 'error',
			'no-misleading-character-class': ['error', { allowEscape: true }],

			// Avisos e compatibilidade com código existente
			'no-empty': ['warn', { allowEmptyCatch: true }],
			'@typescript-eslint/no-explicit-any': 'warn',
			'@typescript-eslint/no-unused-vars': [
				'warn',
				{ argsIgnorePattern: '^_', varsIgnorePattern: '^_' },
			],
			'@angular-eslint/prefer-inject': 'warn',
			'@angular-eslint/no-output-native': 'warn',
			'@angular-eslint/component-selector': 'off',
			'@angular-eslint/directive-selector': 'off',
			'@angular-eslint/component-class-suffix': 'off',
		},
	},
	{
		files: ['**/*.spec.ts'],
		rules: {
			'@typescript-eslint/no-explicit-any': 'off',
			'@typescript-eslint/no-empty-function': 'off',
		},
	},
	{
		files: ['**/*.html'],
		extends: [...angular.configs.templateRecommended],
		rules: {
			// Violações críticas em templates Angular
			'@angular-eslint/template/banana-in-box': 'error',
			'@angular-eslint/template/no-negated-async': 'error',
			'@angular-eslint/template/no-duplicate-attributes': 'error',
			'@angular-eslint/template/eqeqeq': 'warn',
			'@angular-eslint/template/prefer-control-flow': 'warn',
		},
	}
);
